import http from "node:http";
import { execFile } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { promisify } from "node:util";
import { buildOpenApiSpec, renderSwaggerHtml } from "./openapi.mjs";

const execFileAsync = promisify(execFile);

export const ALLOWED_FQBNS = new Set([
  "esp32:esp32:esp32",
  "esp32:esp32:esp32s3",
  "esp32:esp32:esp32c3",
]);

export const CORE_HEADERS = new Set([
  "Arduino.h",
  "WiFi.h",
  "ESPmDNS.h",
  "WiFiUdp.h",
  "ArduinoOTA.h",
  "WebServer.h",
  "Update.h",
  "Wire.h",
  "SPI.h",
  "EEPROM.h",
  "FS.h",
  "SPIFFS.h",
  "LittleFS.h",
  "Preferences.h",
  "HTTPClient.h",
  "WiFiClientSecure.h",
  "esp_camera.h",
]);

export const HEADER_TO_LIBRARY = {
  "ESP32Servo.h": ["ESP32Servo"],
  "Adafruit_NeoPixel.h": ["Adafruit NeoPixel"],
  "DHT.h": ["DHT sensor library", "Adafruit Unified Sensor"],
  "LiquidCrystal_I2C.h": ["LiquidCrystal I2C"],
  "TM1637Display.h": ["TM1637"],
  "LedControl.h": ["LedControl"],
  "ArduinoJson.h": ["ArduinoJson"],
  "PubSubClient.h": ["PubSubClient"],
};

const DEFAULT_PORT = Number.parseInt(process.env.PORT ?? "8080", 10) || 8080;
const DEFAULT_HOST = process.env.HOST ?? "0.0.0.0";
const DEFAULT_ARDUINO_CLI = process.env.ARDUINO_CLI_BIN ?? "arduino-cli";
const COMPILE_TIMEOUT_MS = Number.parseInt(process.env.COMPILE_TIMEOUT_MS ?? "120000", 10) || 120000;
const LIB_TIMEOUT_MS = Number.parseInt(process.env.LIB_TIMEOUT_MS ?? "90000", 10) || 90000;
const MAX_CONCURRENT_COMPILES = Number.parseInt(process.env.MAX_CONCURRENT_COMPILES ?? "2", 10) || 2;
const MAX_QUEUE_LENGTH = Number.parseInt(process.env.MAX_QUEUE_LENGTH ?? "16", 10) || 16;
const MAX_BODY_BYTES = Number.parseInt(process.env.MAX_BODY_BYTES ?? "1048576", 10) || 1048576;
const MAX_JOB_HISTORY = 50;

export function sanitizeSketchName(rawName) {
  const cleaned = String(rawName ?? "")
    .replace(/[^a-zA-Z0-9_-]/g, "_")
    .replace(/^_+/, "")
    .slice(0, 48);
  return cleaned || "kodebalok_sketch";
}

export function sanitizeLibrarySpec(rawName, rawVersion = "") {
  const name = String(rawName ?? "").trim();
  if (!/^[a-zA-Z0-9][a-zA-Z0-9 _.-]{0,79}$/.test(name) || name.includes("..")) {
    return null;
  }
  const version = String(rawVersion ?? "").trim();
  if (version) {
    if (!/^[a-zA-Z0-9._+-]{1,32}$/.test(version)) return null;
    return `${name}@${version}`;
  }
  return name;
}

export function resolveRequiredLibraries(code, requestedLibs = []) {
  const includes = new Set();
  const includeRegex = /^\s*#\s*include\s*[<"]([^">]+)[">]/gm;
  let match;
  while ((match = includeRegex.exec(String(code ?? ""))) !== null) {
    includes.add(match[1].trim());
  }
  for (const item of Array.isArray(requestedLibs) ? requestedLibs : []) {
    if (typeof item === "string" && item.trim()) {
      includes.add(item.trim());
    }
  }

  const libsToEnsure = new Set();
  for (const entry of includes) {
    if (CORE_HEADERS.has(entry)) continue;
    if (HEADER_TO_LIBRARY[entry]) {
      for (const mapped of HEADER_TO_LIBRARY[entry]) {
        libsToEnsure.add(mapped);
      }
    } else if (!entry.endsWith(".h")) {
      const safe = sanitizeLibrarySpec(entry);
      if (safe) libsToEnsure.add(safe);
    }
  }
  return Array.from(libsToEnsure);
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

  return (
    files.find(
      (name) =>
        name.endsWith(".bin") &&
        !name.includes("bootloader") &&
        !name.includes("partitions") &&
        !name.includes("merged")
    ) ?? null
  );
}

export function timingSafeTokenMatch(provided, expected) {
  if (!expected) return true;
  if (!provided) return false;
  const a = crypto.createHash("sha256").update(String(provided)).digest();
  const b = crypto.createHash("sha256").update(String(expected)).digest();
  return crypto.timingSafeEqual(a, b);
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

export async function runArduinoCli(args, { arduinoCliBin = DEFAULT_ARDUINO_CLI, timeoutMs = LIB_TIMEOUT_MS } = {}) {
  const { stdout, stderr } = await execFileAsync(arduinoCliBin, args, {
    timeout: timeoutMs,
    maxBuffer: 10 * 1024 * 1024,
  });
  return { stdout: stdout ?? "", stderr: stderr ?? "" };
}

export function createDefaultLifecycleService(arduinoCliBin = DEFAULT_ARDUINO_CLI) {
  return {
    async version() {
      const { stdout } = await runArduinoCli(["version"], { arduinoCliBin, timeoutMs: 5000 });
      return stdout.trim();
    },
    async listLibraries() {
      const { stdout } = await runArduinoCli(["lib", "list", "--format", "json"], { arduinoCliBin, timeoutMs: 15000 });
      const parsed = JSON.parse(stdout || "{}");
      const rawLibs = Array.isArray(parsed.installed_libraries) ? parsed.installed_libraries : [];
      return rawLibs.map((item) => ({
        name: item.library?.name ?? "",
        version: item.library?.version ?? "",
        author: item.library?.author ?? "",
        sentence: item.library?.sentence ?? "",
        location: item.library?.location ?? "",
      }));
    },
    async searchLibraries(query) {
      const { stdout } = await runArduinoCli(["lib", "search", query, "--format", "json"], {
        arduinoCliBin,
        timeoutMs: 30000,
      });
      const parsed = JSON.parse(stdout || "{}");
      const libs = Array.isArray(parsed.libraries) ? parsed.libraries : [];
      return libs.slice(0, 25).map((lib) => ({
        name: lib.name ?? "",
        latestVersion: lib.latest?.version ?? "",
        author: lib.latest?.author ?? "",
        sentence: lib.latest?.sentence ?? "",
      }));
    },
    async installLibrary(name, version = "") {
      const spec = sanitizeLibrarySpec(name, version);
      if (!spec) throw Object.assign(new Error("Invalid library name or version"), { statusCode: 400 });
      return runArduinoCli(["lib", "install", spec], { arduinoCliBin, timeoutMs: LIB_TIMEOUT_MS });
    },
    async uninstallLibrary(name) {
      const spec = sanitizeLibrarySpec(name);
      if (!spec) throw Object.assign(new Error("Invalid library name"), { statusCode: 400 });
      return runArduinoCli(["lib", "uninstall", spec], { arduinoCliBin, timeoutMs: 30000 });
    },
    async listCores() {
      const { stdout } = await runArduinoCli(["core", "list", "--format", "json"], { arduinoCliBin, timeoutMs: 15000 });
      const parsed = JSON.parse(stdout || "{}");
      return Array.isArray(parsed.platforms) ? parsed.platforms : Array.isArray(parsed) ? parsed : [];
    },
    async updateIndexes() {
      const coreRes = await runArduinoCli(["core", "update-index"], { arduinoCliBin, timeoutMs: LIB_TIMEOUT_MS });
      const libRes = await runArduinoCli(["lib", "update-index"], { arduinoCliBin, timeoutMs: LIB_TIMEOUT_MS });
      return {
        stdout: [coreRes.stdout, libRes.stdout].filter(Boolean).join("\n"),
        stderr: [coreRes.stderr, libRes.stderr].filter(Boolean).join("\n"),
      };
    },
  };
}

export async function compileWithArduinoCli({
  fqbn,
  sketchName,
  code,
  libraries = [],
  autoInstallLibs = true,
  arduinoCliBin = DEFAULT_ARDUINO_CLI,
  lifecycle = createDefaultLifecycleService(arduinoCliBin),
  buildCacheDir = process.env.ARDUINO_BUILD_CACHE_DIR ?? "",
  timeoutMs = COMPILE_TIMEOUT_MS,
}) {
  const safeName = sanitizeSketchName(sketchName);
  const workRoot = await fs.mkdtemp(path.join(os.tmpdir(), "kodebalok-"));
  const sketchDir = path.join(workRoot, safeName);
  const outDir = path.join(workRoot, "out");
  const buildDir = path.join(workRoot, "build");
  const lifecycleLogs = [];
  const installedLibs = [];

  try {
    await fs.mkdir(sketchDir, { recursive: true });
    await fs.mkdir(outDir, { recursive: true });
    await fs.mkdir(buildDir, { recursive: true });

    const requiredLibs = resolveRequiredLibraries(code, libraries);
    if (autoInstallLibs && requiredLibs.length > 0) {
      let existingNames = new Set();
      try {
        const current = await lifecycle.listLibraries();
        existingNames = new Set(current.map((l) => l.name.toLowerCase()));
      } catch {
        // Proceed and attempt install if listing fails
      }

      for (const libName of requiredLibs) {
        if (!existingNames.has(libName.toLowerCase())) {
          lifecycleLogs.push(`[LIB] Installing missing library '${libName}'...`);
          try {
            const installOut = await lifecycle.installLibrary(libName);
            if (installOut.stdout.trim()) lifecycleLogs.push(installOut.stdout.trim());
            installedLibs.push(libName);
          } catch (libErr) {
            lifecycleLogs.push(`[LIB WARN] Could not auto-install '${libName}': ${libErr.message}`);
          }
        }
      }
    }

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

    const fullLog = [...lifecycleLogs, stdout].filter(Boolean).join("\n");

    if (!compileOk) {
      return {
        success: false,
        fqbn,
        sketchName: safeName,
        installedLibs,
        log: fullLog,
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
        installedLibs,
        log: fullLog,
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
      installedLibs,
      log: fullLog || `Compiled ${binName} (${binBuffer.length} bytes) for ${fqbn}`,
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
    "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-API-Key",
  });
  res.end(body);
}

function sendHtml(res, statusCode, html) {
  res.writeHead(statusCode, {
    "Content-Type": "text/html; charset=utf-8",
    "Content-Length": Buffer.byteLength(html),
  });
  res.end(html);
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
  lifecycle = createDefaultLifecycleService(arduinoCliBin),
  apiKey = process.env.API_KEY ?? "",
  maxConcurrent = MAX_CONCURRENT_COMPILES,
  maxQueue = MAX_QUEUE_LENGTH,
} = {}) {
  const semaphore = new Semaphore(maxConcurrent, maxQueue);
  const jobs = new Map();
  const jobOrder = [];

  function recordJob(job) {
    if (!jobs.has(job.id)) {
      jobOrder.push(job.id);
      if (jobOrder.length > MAX_JOB_HISTORY) {
        const oldest = jobOrder.shift();
        jobs.delete(oldest);
      }
    }
    jobs.set(job.id, job);
  }

  function isAuthorized(req) {
    if (!apiKey) return true;
    const headerKey =
      req.headers["x-api-key"] ||
      (typeof req.headers.authorization === "string"
        ? req.headers.authorization.replace(/^Bearer\s+/i, "")
        : "");
    return timingSafeTokenMatch(headerKey, apiKey);
  }

  async function executeCompileJob(jobId, params) {
    const startedAt = new Date().toISOString();
    recordJob({
      id: jobId,
      status: "queued",
      fqbn: params.fqbn,
      sketchName: sanitizeSketchName(params.sketchName),
      createdAt: startedAt,
    });

    await semaphore.acquire();
    try {
      recordJob({
        id: jobId,
        status: "compiling",
        fqbn: params.fqbn,
        sketchName: sanitizeSketchName(params.sketchName),
        createdAt: startedAt,
      });

      const result = await compilerFn({ ...params, arduinoCliBin, lifecycle });
      const finalRecord = {
        id: jobId,
        status: result.success ? "succeeded" : "failed",
        fqbn: params.fqbn,
        sketchName: result.sketchName ?? sanitizeSketchName(params.sketchName),
        sizeBytes: result.sizeBytes ?? 0,
        md5: result.md5 ?? null,
        createdAt: startedAt,
        finishedAt: new Date().toISOString(),
        result,
      };
      recordJob(finalRecord);
      return { ...result, jobId };
    } catch (err) {
      const failRecord = {
        id: jobId,
        status: "failed",
        fqbn: params.fqbn,
        sketchName: sanitizeSketchName(params.sketchName),
        createdAt: startedAt,
        finishedAt: new Date().toISOString(),
        error: err?.message ?? "Unexpected compiler error",
      };
      recordJob(failRecord);
      throw err;
    } finally {
      semaphore.release();
    }
  }

  return http.createServer(async (req, res) => {
    const reqUrl = new URL(req.url ?? "/", "http://localhost");
    const pathname = reqUrl.pathname.replace(/\/+$/, "") || "/";

    if (req.method === "OPTIONS") {
      res.writeHead(204, {
        "Access-Control-Allow-Origin": process.env.CORS_ORIGIN ?? "*",
        "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, Authorization, X-API-Key",
      });
      res.end();
      return;
    }

    // Public endpoints: Swagger UI, OpenAPI spec, Health
    if (req.method === "GET" && (pathname === "/" || pathname === "/docs")) {
      sendHtml(res, 200, renderSwaggerHtml());
      return;
    }

    if (req.method === "GET" && pathname === "/openapi.json") {
      sendJson(res, 200, buildOpenApiSpec({ authEnabled: Boolean(apiKey) }));
      return;
    }

    if (req.method === "GET" && pathname === "/health") {
      let cliVersion = "unknown";
      try {
        cliVersion = await lifecycle.version();
      } catch {
        cliVersion = "unavailable";
      }
      sendJson(res, 200, {
        status: "ok",
        service: "kodebalok-esp32-compiler",
        authEnabled: Boolean(apiKey),
        arduinoCli: cliVersion,
        supportedBoards: Array.from(ALLOWED_FQBNS),
        activeCompiles: semaphore.active,
        queueDepth: semaphore.queue.length,
        swaggerUrl: "/docs",
      });
      return;
    }

    // Auth guard for all protected lifecycle & compile endpoints
    if (!isAuthorized(req)) {
      sendJson(res, 401, {
        success: false,
        error: "Unauthorized: valid X-API-Key or Authorization Bearer token required.",
      });
      return;
    }

    try {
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

      if (req.method === "GET" && pathname === "/cores") {
        const cores = await lifecycle.listCores();
        sendJson(res, 200, { cores });
        return;
      }

      if (req.method === "POST" && pathname === "/cores/update") {
        const out = await lifecycle.updateIndexes();
        sendJson(res, 200, { success: true, log: out.stdout, stderr: out.stderr });
        return;
      }

      if (req.method === "GET" && pathname === "/libraries") {
        const libraries = await lifecycle.listLibraries();
        sendJson(res, 200, { count: libraries.length, libraries });
        return;
      }

      if (req.method === "GET" && pathname === "/libraries/search") {
        const q = (reqUrl.searchParams.get("q") ?? "").trim();
        if (!q || q.length > 64) {
          sendJson(res, 400, { success: false, error: "Query parameter 'q' is required (1..64 chars)." });
          return;
        }
        const results = await lifecycle.searchLibraries(q);
        sendJson(res, 200, { query: q, count: results.length, libraries: results });
        return;
      }

      if (req.method === "POST" && pathname === "/libraries/install") {
        const body = await readJsonBody(req);
        const name = typeof body.name === "string" ? body.name : "";
        const version = typeof body.version === "string" ? body.version : "";
        const out = await lifecycle.installLibrary(name, version);
        sendJson(res, 200, {
          success: true,
          library: sanitizeLibrarySpec(name, version),
          log: out.stdout,
          stderr: out.stderr,
        });
        return;
      }

      if (
        (req.method === "DELETE" && pathname === "/libraries") ||
        (req.method === "POST" && pathname === "/libraries/uninstall")
      ) {
        const body = await readJsonBody(req);
        const name = typeof body.name === "string" ? body.name : "";
        const out = await lifecycle.uninstallLibrary(name);
        sendJson(res, 200, {
          success: true,
          library: sanitizeLibrarySpec(name),
          log: out.stdout,
          stderr: out.stderr,
        });
        return;
      }

      if (req.method === "GET" && pathname === "/jobs") {
        const list = jobOrder
          .slice()
          .reverse()
          .map((id) => {
            const j = jobs.get(id);
            return {
              id: j.id,
              status: j.status,
              fqbn: j.fqbn,
              sketchName: j.sketchName,
              sizeBytes: j.sizeBytes ?? 0,
              createdAt: j.createdAt,
              finishedAt: j.finishedAt ?? null,
            };
          });
        sendJson(res, 200, { count: list.length, jobs: list });
        return;
      }

      if (req.method === "GET" && pathname.startsWith("/jobs/")) {
        const jobId = pathname.slice("/jobs/".length);
        const job = jobs.get(jobId);
        if (!job) {
          sendJson(res, 404, { success: false, error: `Job '${jobId}' not found.` });
          return;
        }
        sendJson(res, 200, job);
        return;
      }

      if (req.method === "POST" && pathname === "/compile") {
        const body = await readJsonBody(req);
        const fqbn = typeof body.fqbn === "string" ? body.fqbn.trim() : "";
        const code = typeof body.code === "string" ? body.code : "";
        const sketchName = typeof body.sketchName === "string" ? body.sketchName : "kodebalok_sketch";
        const libraries = Array.isArray(body.libraries) ? body.libraries : [];
        const autoInstallLibs = body.autoInstallLibs !== false;
        const isAsync = reqUrl.searchParams.get("async") === "true";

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

        const jobId = crypto.randomUUID();
        const params = { fqbn, sketchName, code, libraries, autoInstallLibs };

        if (isAsync) {
          executeCompileJob(jobId, params).catch(() => {});
          sendJson(res, 202, {
            accepted: true,
            jobId,
            statusUrl: `/jobs/${jobId}`,
          });
          return;
        }

        const result = await executeCompileJob(jobId, params);
        sendJson(res, 200, result);
        return;
      }

      sendJson(res, 404, { error: `Route not found: ${req.method} ${pathname}` });
    } catch (err) {
      const code = err?.statusCode ?? (String(err?.message).includes("busy") ? 503 : 500);
      sendJson(res, code, {
        success: false,
        error: err?.message ?? "Unexpected server error",
      });
    }
  });
}

const isDirectRun =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(new URL(import.meta.url).pathname);
if (isDirectRun) {
  const server = createCompilerServer();
  server.listen(DEFAULT_PORT, DEFAULT_HOST, () => {
    console.log(`[kodebalok-compiler] Listening on http://${DEFAULT_HOST}:${DEFAULT_PORT} (Swagger UI at /docs)`);
  });

  const shutdown = () => {
    console.log("[kodebalok-compiler] Shutting down...");
    server.close(() => process.exit(0));
  };
  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);
}
