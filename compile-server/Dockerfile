FROM node:20-bookworm-slim

ENV DEBIAN_FRONTEND=noninteractive \
    PORT=8080 \
    HOST=0.0.0.0 \
    ARDUINO_DIRECTORIES_DATA=/opt/arduino-data \
    ARDUINO_DIRECTORIES_USER=/opt/arduino-user \
    ARDUINO_DIRECTORIES_DOWNLOADS=/opt/arduino-downloads \
    ARDUINO_BUILD_CACHE_DIR=/opt/arduino-cache

RUN apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates \
    curl \
    python3 \
    python3-serial \
    && rm -rf /var/lib/apt/lists/*

# Install official arduino-cli
RUN curl -fsSL https://raw.githubusercontent.com/arduino/arduino-cli/master/install.sh | BINDIR=/usr/local/bin sh \
    && arduino-cli version

# Configure Espressif ESP32 board index and install esp32 core + KodeBalok libraries
RUN mkdir -p /opt/arduino-data /opt/arduino-user /opt/arduino-downloads /opt/arduino-cache \
    && arduino-cli config init \
    && arduino-cli config add board_manager.additional_urls https://raw.githubusercontent.com/espressif/arduino-esp32/gh-pages/package_esp32_index.json \
    && arduino-cli core update-index \
    && arduino-cli core install esp32:esp32 \
    && arduino-cli lib install \
      "ESP32Servo" \
      "Adafruit NeoPixel" \
      "DHT sensor library" \
      "Adafruit Unified Sensor" \
      "LiquidCrystal I2C" \
      "TM1637" \
      "LedControl" \
    && rm -rf /opt/arduino-downloads/*

# Pre-warm ESP32 core build cache for faster subsequent compiles
RUN mkdir -p /tmp/warmup/warmup \
    && printf 'void setup() {}\nvoid loop() {}\n' > /tmp/warmup/warmup/warmup.ino \
    && arduino-cli compile --fqbn esp32:esp32:esp32 --build-cache-path /opt/arduino-cache /tmp/warmup/warmup \
    && rm -rf /tmp/warmup

WORKDIR /app
COPY package.json server.mjs openapi.mjs ./

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD curl -fsS http://localhost:8080/health || exit 1

CMD ["node", "server.mjs"]
