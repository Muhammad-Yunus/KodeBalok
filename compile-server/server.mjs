import http from "node:http";
import { execFile } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { promisify } from "node:util";

const execFileAsync = promisify(execFile);

export const ALLOWED_FQBNS = new Set([
  "esp32:esp32:esp32",
  "esp32:esp32:esp32s3",
  "esp32:esp32:esp32c3",
]);

const DEFAULT_PORT = Number.parseInt(process.env.PORT ?? "8080", 10) || 8080;
const DEFAULT_HOST = process.env.HOST ?? "0.0.0.0";
const DEFAULT_ARDUINO_CLI = process.env.ARDUINO_CLI_BIN ?? "arduino-cli";
const COMPILE_TIMEOUT_MS = Number.parseInt(process.env.COMPILE_TIMEOUT_MS ?? "120000", 10) || 120000;
const MAX_CONCURRENT_COMPILES = Number.parseInt(process.env.MAX_CONCURRENT_COMPILES ?? "2", 10) || 2;
const MAX_QUEUE_LENGTH = Number.parseInt(process.env.MAX_QUEUE_LENGTH ?? "16", 10) || 16;
const MAX_BODY_BYTES = Number.parseInt(process.env.MAX_BODY_BYTES ?? "1048576", 10) || 1048576;

export function sanitizeSketchName(rawName) {
  const cleaned = String(rawName ?? "")
    .replace(/[^a-zA-Z0-9_-]/g, "_")
    .replace(/^_+/, "")
    .slice(0, 48);
  return cleaned || "kodebalok_sketch";
}

export function pickFirmwareBinary(files, sketchName) {
  const exact = `${sketchName}.ino.bin`;
  if (files.includes(exact)) return exact;

  const fallbackInoBin = files.find(
    (name) =>
      name.endsWith(".ino.bin") &&
      !name.endsWith(".bootloader.bin") &&
      !name.endsWith(".partitions.bin") &&
      !name.endsWith(".merged.bin")
  );
  if (fallbackInoBin) return fallbackInoBin;

  return files.find(
    (name) =>
      name.endsWith(".bin") &&
      !name.includes("bootloader") &&
      !name.includes("partitions") &&
      !name.includes("merged")
  ) ?? null;
}

class Semaphore {
  constructor(limit, maxQueue) {
    this.limit = limit;
    this.maxQueue = maxQueue;
    this.active = 0;
    this.queue = [];
  }

  acquire() {
    if (this.active < this.limit) {
      this.active += 1;
      return Promise.resolve();
    }
    if (this.queue.length >= this.maxQueue) {
      return Promise.reject(new Error("Compiler server is busy. Please try again in a moment."));
    }
    return new Promise((resolve) => {
      this.queue.push(resolve);
    });
  }

  release() {
    if (this.queue.length > 0) {
      const next = this.queue.shift();
      next();
    } else if (this.active > 0) {
      this.active -= 1;
    }
  }
}

export async function compileWithArduinoCli({
  fqbn,
  sketchName,
  code,
  arduinoCliBin = DEFAULT_ARDUINO_CLI,
  buildCacheDir = process.env.ARDUINO_BUILD_CACHE_DIR ?? "",
  timeoutMs = COMPILE_TIMEOUT_MS,
}) {
  const safeName = sanitizeSketchName(sketchName);
  const workRoot = await fs.mkdtemp(path.join(os.tmpdir(), "kodebalok-"));
  const sketchDir = path.join(workRoot, safeName);
  const outDir = path.join(workRoot, "out");
  const buildDir = path.join(workRoot, "build");

  try {
    await fs.mkdir(sketchDir, { recursive: true });
    await fs.mkdir(outDir, { recursive: true });
    await fs.mkdir(buildDir, { recursive: true });

    const inoPath = path.join(sketchDir, `${safeName}.ino`);
    await fs.writeFile(inoPath, code, "utf8");

    const args = [
      "compile",
      "--fqbn",
      fqbn,
      "--warnings",
      "default",
      "--build-path",
      buildDir,
      "--output-dir",
      outDir,
    ];
    if (buildCacheDir) {
      args.push("--build-cache-path", buildCacheDir);
    }
    args.push(sketchDir);

    let stdout = "";
    let stderr = "";
    let compileOk = true;

    try {
      const result = await execFileAsync(arduinoCliBin, args, {
        timeout: timeoutMs,
        maxBuffer: 10 * 1024 * 1024,
      });
      stdout = result.stdout ?? "";
      stderr = result.stderr ?? "";
    } catch (err) {
      compileOk = false;
      stdout = err.stdout ?? "";
      stderr = err.stderr ?? err.message ?? "arduino-cli execution failed";
    }

    if (!compileOk) {
      return {
        success: false,
        fqbn,
        sketchName: safeName,
        log: stdout,
        stderr,
      };
    }

    const outFiles = await fs.readdir(outDir);
    const binName = pickFirmwareBinary(outFiles, safeName);
    if (!binName) {
      return {
        success: false,
        fqbn,
        sketchName: safeName,
        log: stdout,
        stderr: stderr || `Build finished but no .ino.bin output was produced in ${outFiles.join(", ")}`,
      };
    }

    const binBuffer = await fs.readFile(path.join(outDir, binName));
    const md5 = crypto.createHash("md5").update(binBuffer).digest("hex");

    return {
      success: true,
      fqbn,
      sketchName: safeName,
      binaryFile: binName,
      sizeBytes: binBuffer.length,
      md5,
      log: stdout || `Compiled ${binName} (${binBuffer.length} bytes) for ${fqbn}`,
      stderr,
      firmwareBase64: binBuffer.toString("base64"),
    };
  } finally {
    await fs.rm(workRoot, { recursive: true, force: true }).catch(() => {});
  }
}

function sendJson(res, statusCode, data) {
  const body = JSON.stringify(data);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Access-Control-Allow-Origin": process.env.CORS_ORIGIN ?? "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-API-Key",
  });
  res.end(body);
}

function readJsonBody(req, maxBytes = MAX_BODY_BYTES) {
  return new Promise((resolve, reject) => {
    let totalBytes = 0;
    const chunks = [];

    req.on("data", (chunk) => {
      totalBytes += chunk.length;
      if (totalBytes > maxBytes) {
        req.destroy();
        reject(Object.assign(new Error(`Request payload exceeds ${maxBytes} bytes`), { statusCode: 413 }));
        return;
      }
      chunks.push(chunk);
    });

    req.on("end", () => {
      try {
        const raw = Buffer.concat(chunks).toString("utf8");
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(Object.assign(new Error("Invalid JSON request body"), { statusCode: 400 }));
      }
    });

    req.on("error", (err) => {
      reject(Object.assign(err, { statusCode: 400 }));
    });
  });
}

export function createCompilerServer({
  compilerFn = compileWithArduinoCli,
  arduinoCliBin = DEFAULT_ARDUINO_CLI,
  apiKey = process.env.API_KEY ?? "",
  maxConcurrent = MAX_CONCURRENT_COMPILES,
  maxQueue = MAX_QUEUE_LENGTH,
} = {}) {
  const semaphore = new Semaphore(maxConcurrent, maxQueue);

  return http.createServer(async (req, res) => {
    const reqUrl = new URL(req.url ?? "/", "http://localhost");
    const pathname = reqUrl.pathname.replace(/\/+$/, "") || "/";

    if (req.method === "OPTIONS") {
      res.writeHead(204, {
        "Access-Control-Allow-Origin": process.env.CORS_ORIGIN ?? "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, Authorization, X-API-Key",
      });
      res.end();
      return;
    }

    if (req.method === "GET" && pathname === "/health") {
      let cliVersion = "unknown";
      try {
        const { stdout } = await execFileAsync(arduinoCliBin, ["version"], { timeout: 5000 });
        cliVersion = stdout.trim();
      } catch {
        cliVersion = "unavailable";
      }
      sendJson(res, 200, {
        status: "ok",
        service: "kodebalok-esp32-compiler",
        arduinoCli: cliVersion,
        supportedBoards: Array.from(ALLOWED_FQBNS),
        activeCompiles: semaphore.active,
        queueDepth: semaphore.queue.length,
      });
      return;
    }

    if (req.method === "GET" && pathname === "/boards") {
      sendJson(res, 200, {
        boards: [
          { name: "ESP32 DevKit v1", fqbn: "esp32:esp32:esp32" },
          { name: "ESP32-S3 DevKitC", fqbn: "esp32:esp32:esp32s3" },
          { name: "ESP32-C3 SuperMini", fqbn: "esp32:esp32:esp32c3" },
        ],
      });
      return;
    }

    if (req.method === "POST" && pathname === "/compile") {
      if (apiKey) {
        const headerKey = req.headers["x-api-key"] || req.headers.authorization?.replace(/^Bearer\s+/i, "");
        if (headerKey !== apiKey) {
          sendJson(res, 401, { success: false, error: "Unauthorized: invalid or missing API key." });
          return;
        }
      }

      let body;
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, err.statusCode ?? 400, { success: false, error: err.message });
        return;
      }

      const fqbn = typeof body.fqbn === "string" ? body.fqbn.trim() : "";
      const code = typeof body.code === "string" ? body.code : "";
      const sketchName = typeof body.sketchName === "string" ? body.sketchName : "kodebalok_sketch";

      if (!ALLOWED_FQBNS.has(fqbn)) {
        sendJson(res, 400, {
          success: false,
          error: `Unsupported fqbn '${fqbn}'. Allowed: ${Array.from(ALLOWED_FQBNS).join(", ")}`,
        });
        return;
      }

      if (!code.trim()) {
        sendJson(res, 400, {
          success: false,
          error: "Field 'code' must be a non-empty Arduino C++ sketch string.",
        });
        return;
      }

      try {
        await semaphore.acquire();
      } catch (busyErr) {
        sendJson(res, 503, { success: false, error: busyErr.message });
        return;
      }

      try {
        const result = await compilerFn({ fqbn, sketchName, code, arduinoCliBin });
        sendJson(res, 200, result);
      } catch (err) {
        sendJson(res, 500, {
          success: false,
          log: "",
          stderr: err?.message ?? "Unexpected compiler error",
        });
      } finally {
        semaphore.release();
      }
      return;
    }

    sendJson(res, 404, { error: `Route not found: ${req.method} ${pathname}` });
  });
}

const isDirectRun = process.argv[1] && path.resolve(process.argv[1]) === path.resolve(new URL(import.meta.url).pathname);
if (isDirectRun) {
  const server = createCompilerServer();
  server.listen(DEFAULT_PORT, DEFAULT_HOST, () => {
    console.log(`[kodebalok-compiler] Listening on http://${DEFAULT_HOST}:${DEFAULT_PORT}`);
  });

  const shutdown = () => {
    console.log("[kodebalok-compiler] Shutting down...");
    server.close(() => process.exit(0));
  };
  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);
}
