import test from "node:test";
import assert from "node:assert/strict";
import {
  createCompilerServer,
  pickFirmwareBinary,
  resolveRequiredLibraries,
  sanitizeLibrarySpec,
  sanitizeSketchName,
} from "../server.mjs";

test("sanitizeSketchName and sanitizeLibrarySpec block unsafe inputs", () => {
  assert.equal(sanitizeSketchName("../../etc/passwd"), "etc_passwd");
  assert.equal(sanitizeSketchName("My ESP32 Sketch!"), "My_ESP32_Sketch_");
  assert.equal(sanitizeSketchName("___"), "kodebalok_sketch");

  assert.equal(sanitizeLibrarySpec("Adafruit NeoPixel"), "Adafruit NeoPixel");
  assert.equal(sanitizeLibrarySpec("DHT sensor library", "1.4.6"), "DHT sensor library@1.4.6");
  assert.equal(sanitizeLibrarySpec("bad;rm -rf /"), null);
  assert.equal(sanitizeLibrarySpec("../evil"), null);
});

test("resolveRequiredLibraries maps #include headers and ignores core ESP32 headers", () => {
  const code = `
    #include <WiFi.h>
    #include <ArduinoOTA.h>
    #include <ESP32Servo.h>
    #include <DHT.h>
  `;
  const libs = resolveRequiredLibraries(code, ["WiFi.h", "LiquidCrystal_I2C.h"]);
  assert.deepEqual(libs.sort(), [
    "Adafruit Unified Sensor",
    "DHT sensor library",
    "ESP32Servo",
    "LiquidCrystal I2C",
  ].sort());
});

test("pickFirmwareBinary ignores bootloader, partitions, and merged binaries", () => {
  const files = [
    "demo.ino.bootloader.bin",
    "demo.ino.partitions.bin",
    "demo.ino.merged.bin",
    "demo.ino.elf",
    "demo.ino.bin",
  ];
  assert.equal(pickFirmwareBinary(files, "demo"), "demo.ino.bin");
});

test("Swagger UI, API Key auth, library lifecycle, and async/sync compile work end-to-end", async () => {
  const installed = new Map([["ESP32Servo", { name: "ESP32Servo", version: "3.0.5" }]]);
  const mockLifecycle = {
    version: async () => "arduino-cli Version: 1.1.1",
    listLibraries: async () => Array.from(installed.values()),
    searchLibraries: async (q) => [{ name: `${q}Lib`, latestVersion: "1.0.0" }],
    installLibrary: async (name, version) => {
      installed.set(name, { name, version: version || "1.0.0" });
      return { stdout: `Installed ${name}`, stderr: "" };
    },
    uninstallLibrary: async (name) => {
      installed.delete(name);
      return { stdout: `Uninstalled ${name}`, stderr: "" };
    },
    listCores: async () => [{ id: "esp32:esp32", installed_version: "3.1.1" }],
    updateIndexes: async () => ({ stdout: "Updated indexes", stderr: "" }),
  };

  const server = createCompilerServer({
    apiKey: "secret-token-123",
    lifecycle: mockLifecycle,
    compilerFn: async ({ fqbn, sketchName, code }) => {
      const bin = Buffer.from(`BIN:${fqbn}:${sketchName}:${code.length}`);
      return {
        success: true,
        fqbn,
        sketchName,
        binaryFile: `${sketchName}.ino.bin`,
        sizeBytes: bin.length,
        md5: "0123456789abcdef0123456789abcdef",
        installedLibs: [],
        log: "Sketch uses 248000 bytes",
        stderr: "",
        firmwareBase64: bin.toString("base64"),
      };
    },
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  const authHeaders = {
    "Content-Type": "application/json",
    "X-API-Key": "secret-token-123",
  };

  try {
    // Public Swagger & Health
    const docsRes = await fetch(`${baseUrl}/docs`);
    assert.equal(docsRes.status, 200);
    assert.match(await docsRes.text(), /SwaggerUIBundle/);

    const specRes = await fetch(`${baseUrl}/openapi.json`);
    assert.equal(specRes.status, 200);
    const spec = await specRes.json();
    assert.equal(spec.openapi, "3.0.3");
    assert.ok(spec.paths["/compile"]);
    assert.ok(spec.paths["/libraries/install"]);

    const healthRes = await fetch(`${baseUrl}/health`);
    const health = await healthRes.json();
    assert.equal(health.authEnabled, true);

    // Protected route rejects missing auth
    const unauthRes = await fetch(`${baseUrl}/libraries`);
    assert.equal(unauthRes.status, 401);

    // Library lifecycle with auth
    const installRes = await fetch(`${baseUrl}/libraries/install`, {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({ name: "TM1637", version: "1.2.0" }),
    });
    assert.equal(installRes.status, 200);

    const listRes = await fetch(`${baseUrl}/libraries`, { headers: { Authorization: "Bearer secret-token-123" } });
    const listData = await listRes.json();
    assert.equal(listData.count, 2);

    // Sync compile
    const compileRes = await fetch(`${baseUrl}/compile`, {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({
        fqbn: "esp32:esp32:esp32",
        sketchName: "blink_test",
        code: "void setup() { pinMode(2, OUTPUT); }\nvoid loop() {}",
      }),
    });
    assert.equal(compileRes.status, 200);
    const compiled = await compileRes.json();
    assert.equal(compiled.success, true);
    assert.ok(compiled.jobId);

    // Job status lookup
    const jobRes = await fetch(`${baseUrl}/jobs/${compiled.jobId}`, { headers: authHeaders });
    assert.equal(jobRes.status, 200);
    const job = await jobRes.json();
    assert.equal(job.status, "succeeded");
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
