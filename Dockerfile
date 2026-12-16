# Build stage - use Android SDK image with Gradle
FROM docker.io/library/eclipse-temurin:17-jdk AS base

# Install Android SDK
ENV ANDROID_SDK_ROOT=/opt/android-sdk
ENV ANDROID_HOME=/opt/android-sdk
ENV PATH=${PATH}:${ANDROID_SDK_ROOT}/cmdline-tools/latest/bin:${ANDROID_SDK_ROOT}/platform-tools:${ANDROID_SDK_ROOT}/build-tools/34.0.0

RUN apt-get update && apt-get install -y wget unzip && \
    mkdir -p ${ANDROID_SDK_ROOT}/cmdline-tools && \
    wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O /tmp/cmdline-tools.zip && \
    unzip -q /tmp/cmdline-tools.zip -d ${ANDROID_SDK_ROOT}/cmdline-tools && \
    mv ${ANDROID_SDK_ROOT}/cmdline-tools/cmdline-tools ${ANDROID_SDK_ROOT}/cmdline-tools/latest && \
    yes | ${ANDROID_SDK_ROOT}/cmdline-tools/latest/bin/sdkmanager --licenses && \
    ${ANDROID_SDK_ROOT}/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0" "build-tools;33.0.1" "platform-tools" && \
    rm -rf /tmp/cmdline-tools.zip /var/lib/apt/lists/*

# Lightweight environment stage for local builds.
# Source code and Gradle files are mounted from the host, and the dependency
# cache lives in the habitwork-gradle volume, so image rebuilds are rare.
FROM base AS builder-env

# Install Gradle
ENV GRADLE_VERSION=8.7
ENV GRADLE_HOME=/opt/gradle
ENV PATH=${PATH}:${GRADLE_HOME}/bin

RUN wget -q https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip -O /tmp/gradle.zip && \
    unzip -q /tmp/gradle.zip -d /opt && \
    mv /opt/gradle-${GRADLE_VERSION} ${GRADLE_HOME} && \
    rm /tmp/gradle.zip

WORKDIR /app

# Full image that bakes the APK. Used by the runtime stage.
FROM builder-env AS builder

# Copy gradle files
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY app/build.gradle.kts app/
COPY app/proguard-rules.pro app/

# Download dependencies
RUN gradle :app:dependencies --no-daemon || true

# Copy source code
COPY . .

# Build the app
RUN gradle :app:assembleDebug --no-daemon

# Runtime stage
FROM base AS runtime

WORKDIR /app

# Install apktool for testing
RUN apt-get update && apt-get install -y apktool && rm -rf /var/lib/apt/lists/*

# Copy built APK
COPY --from=builder /app/app/build/outputs/apk/debug/app-debug.apk /app/habitwork.apk

# Expose port for debugging if needed
EXPOSE 5005

CMD ["bash"]
