# Build environment for Kazetsumi: JDK 21, Python 3.14, the Android SDK, build tools and NDK.
# CI builds this image and runs the tests and a debug build inside it
# (.github/workflows/docker.yml). Locally, after `git submodule update --init`:
#   docker build -t kazetsumi . && docker run --rm kazetsumi
FROM eclipse-temurin:21-jdk-noble

ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_NDK_HOME=/opt/android-sdk/ndk/26.3.11579264
ENV PATH="${ANDROID_HOME}/cmdline-tools/latest/bin:${PATH}"

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip zip openssl git \
    && rm -rf /var/lib/apt/lists/*

# Python 3.14, the minor of the bundled CPython (the engine's .pyc files must match it),
# installed by a pinned uv as python3 ahead of the system one.
COPY --from=ghcr.io/astral-sh/uv:0.13.13 /uv /usr/local/bin/uv
RUN uv python install 3.14 \
    && ln -s "$(uv python find 3.14)" /usr/local/bin/python3

# Android command-line tools, pinned by version and checksum (from Google's repository2-3.xml).
ARG CMDLINE_TOOLS=17093898
ARG CMDLINE_TOOLS_SHA1=004febf4fc1c08a429c3a8bb9811ce5b48c69652
RUN curl -fsSL -o /tmp/cmdline-tools.zip \
        "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip" \
    && echo "${CMDLINE_TOOLS_SHA1}  /tmp/cmdline-tools.zip" | sha1sum -c - \
    && mkdir -p "${ANDROID_HOME}/cmdline-tools" \
    && unzip -q /tmp/cmdline-tools.zip -d "${ANDROID_HOME}/cmdline-tools" \
    && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
    && rm /tmp/cmdline-tools.zip

# SDK parts the build needs: compileSdk 37, build-tools 37.0.0, NDK 26.3.
RUN yes | sdkmanager --licenses > /dev/null \
    && sdkmanager --install "platforms;android-37.0" "build-tools;37.0.0" "ndk;26.3.11579264" > /dev/null

WORKDIR /src
COPY . .
CMD ["sh", "-c", "python3 -m unittest discover -s engine/python/tests -t engine/python && KAZETSUMI_ABIS=x86_64 tools/prepare-engine.sh && ./gradlew --no-daemon testDebugUnitTest assembleDebug -PabiFilter=x86_64"]
