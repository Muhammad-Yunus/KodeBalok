import test from "node:test";
import assert from "node:assert/strict";
import { createCompilerServer, pickFirmwareBinary, sanitizeSketchName } from "../server.mjs";

test("sanitizeSketchName strips unsafe path characters", () => {
  assert.equal(sanitizeSketchName("../../etc/passwd"), "etc_passwd");
  assert.equal(sanitizeSketchName("My ESP32 Sketch!"), "My_ESP32_Sketch_");
  assert.equal(sanitizeSketchName("___"), "kodebalok_sketch");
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

test("GET /health and POST /compile validate inputs and return firmware payload", async () => {
  const server = createCompilerServer({
    compilerFn: async ({ fqbn, sketchName, code }) => {
      const bin = Buffer.from(`BIN:${fqbn}:${sketchName}:${code.length}`);
      return {
        success: true,
        fqbn,
        sketchName,
        binaryFile: `${sketchName}.ino.bin`,
        sizeBytes: bin.length,
        md5: "0123456789abcdef0123456789abcdef",
        log: "Sketch uses 248000 bytes",
        stderr: "",
        firmwareBase64: bin.toString("base64"),
      };
    },
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    const healthRes = await fetch(`${baseUrl}/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.status, "ok");
    assert.ok(health.supportedBoards.includes("esp32:esp32:esp32"));

    const badFqbnRes = await fetch(`${baseUrl}/compile`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ fqbn: "evil:board:sh", code: "void setup(){}" }),
    });
    assert.equal(badFqbnRes.status, 400);

    const compileRes = await fetch(`${baseUrl}/compile`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        fqbn: "esp32:esp32:esp32",
        sketchName: "blink_test",
        code: "void setup() { pinMode(2, OUTPUT); }\nvoid loop() {}",
      }),
    });
    assert.equal(compileRes.status, 200);
    const compiled = await compileRes.json();
    assert.equal(compiled.success, true);
    assert.ok(compiled.firmwareBase64.length > 0);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
