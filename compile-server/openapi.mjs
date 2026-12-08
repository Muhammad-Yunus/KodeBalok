export function buildOpenApiSpec({ authEnabled = false } = {}) {
  const security = authEnabled ? [{ ApiKeyAuth: [] }, { BearerAuth: [] }] : [];

  return {
    openapi: "3.0.3",
    info: {
      title: "KodeBalok ESP32 Compiler & Lifecycle API",
      version: "2.0.0",
      description:
        "Production arduino-cli backend for KodeBalok Android IDE. Supports ESP32 C++ compilation (.ino.bin + MD5), Arduino library lifecycle management, board/core discovery, async build job tracking, and API Key authentication.",
    },
    servers: [{ url: "/", description: "Current compiler server" }],
    tags: [
      { name: "System", description: "Health & service metadata" },
      { name: "Compile", description: "Compile Arduino ESP32 C++ into .ino.bin firmware" },
      { name: "Libraries", description: "Arduino Library Manager lifecycle" },
      { name: "Boards & Cores", description: "ESP32 FQBN & core index management" },
      { name: "Jobs", description: "Compilation job history & async status" },
    ],
    components: {
      securitySchemes: {
        ApiKeyAuth: {
          type: "apiKey",
          in: "header",
          name: "X-API-Key",
          description: "API key configured via API_KEY environment variable",
        },
        BearerAuth: {
          type: "http",
          scheme: "bearer",
          description: "Authorization: Bearer <API_KEY>",
        },
      },
      schemas: {
        CompileRequest: {
          type: "object",
          required: ["fqbn", "code"],
          properties: {
            fqbn: {
              type: "string",
              enum: ["esp32:esp32:esp32", "esp32:esp32:esp32s3", "esp32:esp32:esp32c3"],
              example: "esp32:esp32:esp32",
            },
            sketchName: { type: "string", example: "kodebalok_blink" },
            code: {
              type: "string",
              example: "void setup() {\n  pinMode(2, OUTPUT);\n}\nvoid loop() {\n  digitalWrite(2, HIGH);\n  delay(500);\n}",
            },
            libraries: {
              type: "array",
              items: { type: "string" },
              example: ["WiFi.h", "ESP32Servo.h"],
            },
            autoInstallLibs: {
              type: "boolean",
              default: true,
              description: "Automatically install missing Arduino libraries before compiling",
            },
          },
        },
        CompileResponse: {
          type: "object",
          properties: {
            success: { type: "boolean" },
            jobId: { type: "string" },
            fqbn: { type: "string" },
            sketchName: { type: "string" },
            binaryFile: { type: "string" },
            sizeBytes: { type: "integer" },
            md5: { type: "string" },
            installedLibs: { type: "array", items: { type: "string" } },
            log: { type: "string" },
            stderr: { type: "string" },
            firmwareBase64: { type: "string" },
          },
        },
        LibraryInstallRequest: {
          type: "object",
          required: ["name"],
          properties: {
            name: { type: "string", example: "Adafruit NeoPixel" },
            version: { type: "string", example: "1.12.3" },
          },
        },
        LibraryUninstallRequest: {
          type: "object",
          required: ["name"],
          properties: {
            name: { type: "string", example: "Adafruit NeoPixel" },
          },
        },
      },
    },
    paths: {
      "/health": {
        get: {
          tags: ["System"],
          summary: "Check compiler server health",
          responses: {
            200: { description: "Server health, arduino-cli version, auth mode, queue depth" },
          },
        },
      },
      "/boards": {
        get: {
          tags: ["Boards & Cores"],
          summary: "List supported ESP32 target boards",
          security,
          responses: {
            200: { description: "Supported ESP32 boards & installed board details" },
            401: { description: "Unauthorized (missing/invalid API key)" },
          },
        },
      },
      "/cores": {
        get: {
          tags: ["Boards & Cores"],
          summary: "List installed Arduino cores",
          security,
          responses: {
            200: { description: "Installed cores from arduino-cli" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/cores/update": {
        post: {
          tags: ["Boards & Cores"],
          summary: "Update board and library package indexes",
          security,
          responses: {
            200: { description: "Index update output" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/libraries": {
        get: {
          tags: ["Libraries"],
          summary: "List installed Arduino libraries",
          security,
          responses: {
            200: { description: "Installed libraries list" },
            401: { description: "Unauthorized" },
          },
        },
        delete: {
          tags: ["Libraries"],
          summary: "Uninstall an Arduino library",
          security,
          requestBody: {
            required: true,
            content: {
              "application/json": { schema: { $ref: "#/components/schemas/LibraryUninstallRequest" } },
            },
          },
          responses: {
            200: { description: "Uninstall result" },
            400: { description: "Invalid library name" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/libraries/search": {
        get: {
          tags: ["Libraries"],
          summary: "Search Arduino Library Manager registry",
          security,
          parameters: [
            { name: "q", in: "query", required: true, schema: { type: "string" }, example: "DHT" },
          ],
          responses: {
            200: { description: "Matching Arduino libraries" },
            400: { description: "Missing query parameter q" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/libraries/install": {
        post: {
          tags: ["Libraries"],
          summary: "Install an Arduino library at runtime",
          security,
          requestBody: {
            required: true,
            content: {
              "application/json": { schema: { $ref: "#/components/schemas/LibraryInstallRequest" } },
            },
          },
          responses: {
            200: { description: "Install output log" },
            400: { description: "Invalid library name" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/libraries/uninstall": {
        post: {
          tags: ["Libraries"],
          summary: "Uninstall an Arduino library (POST alias)",
          security,
          requestBody: {
            required: true,
            content: {
              "application/json": { schema: { $ref: "#/components/schemas/LibraryUninstallRequest" } },
            },
          },
          responses: {
            200: { description: "Uninstall result" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/compile": {
        post: {
          tags: ["Compile"],
          summary: "Compile ESP32 Arduino C++ into .ino.bin firmware",
          security,
          parameters: [
            {
              name: "async",
              in: "query",
              required: false,
              schema: { type: "boolean", default: false },
              description: "If true, returns 202 with jobId immediately for polling via GET /jobs/{id}",
            },
          ],
          requestBody: {
            required: true,
            content: {
              "application/json": { schema: { $ref: "#/components/schemas/CompileRequest" } },
            },
          },
          responses: {
            200: {
              description: "Compile finished (includes firmwareBase64, md5, logs)",
              content: {
                "application/json": { schema: { $ref: "#/components/schemas/CompileResponse" } },
              },
            },
            202: { description: "Async compile job accepted" },
            400: { description: "Validation error (unsupported fqbn or empty code)" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/jobs": {
        get: {
          tags: ["Jobs"],
          summary: "List recent compile jobs",
          security,
          responses: {
            200: { description: "Recent compile jobs (up to 50)" },
            401: { description: "Unauthorized" },
          },
        },
      },
      "/jobs/{id}": {
        get: {
          tags: ["Jobs"],
          summary: "Get status and output of a compile job",
          security,
          parameters: [
            { name: "id", in: "path", required: true, schema: { type: "string" } },
          ],
          responses: {
            200: { description: "Job detail & result" },
            404: { description: "Job not found" },
            401: { description: "Unauthorized" },
          },
        },
      },
    },
  };
}

export function renderSwaggerHtml() {
  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>KodeBalok ESP32 Compiler API — Swagger UI</title>
  <link rel="stylesheet" href="https://unpkg.com/swagger-ui-dist@5/swagger-ui.css" />
  <style>
    body { margin: 0; background: #FFF8F5; font-family: system-ui, -apple-system, sans-serif; }
    .topbar-banner {
      background: linear-gradient(90deg, #E84A7F, #FF9E7A);
      color: #fff;
      padding: 14px 24px;
      display: flex;
      justify-content: space-between;
      align-items: center;
      box-shadow: 0 2px 10px rgba(0,0,0,0.08);
    }
    .topbar-banner h1 { margin: 0; font-size: 18px; font-weight: 700; }
    .topbar-banner span { font-size: 13px; opacity: 0.92; }
    .swagger-ui .topbar { display: none; }
  </style>
</head>
<body>
  <div class="topbar-banner">
    <div>
      <h1>KodeBalok ESP32 Compiler &amp; Lifecycle API</h1>
      <span>arduino-cli &bull; OpenAPI 3.0.3 &bull; Use <b>Authorize</b> if API_KEY is enabled</span>
    </div>
    <a href="/openapi.json" style="color:#fff;font-weight:600;text-decoration:none;background:rgba(255,255,255,0.2);padding:6px 12px;border-radius:8px;">openapi.json</a>
  </div>
  <div id="swagger-ui"></div>
  <script src="https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js"></script>
  <script>
    window.onload = () => {
      if (window.SwaggerUIBundle) {
        window.ui = SwaggerUIBundle({
          url: "/openapi.json",
          dom_id: "#swagger-ui",
          deepLinking: true,
          persistAuthorization: true,
        });
      } else {
        document.getElementById("swagger-ui").innerHTML =
          '<p style="padding:24px;">Swagger UI bundle could not load (offline environment). View raw OpenAPI spec at <a href="/openapi.json">/openapi.json</a>.</p>';
      }
    };
  </script>
</body>
</html>`;
}
