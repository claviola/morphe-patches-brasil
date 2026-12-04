# Development environment for morphe-patches-brasil.
# Builds with Docker or Podman:  docker build -t mpb-dev -f Containerfile .
# (podman build -t mpb-dev -f Containerfile .  works identically)
#
# All tools install under /opt/morphe-tools via the pinned, checksum-verified
# tools/bootstrap.sh. Nothing else is baked in: the GitHub token, signing
# keystore and app files are supplied at run time, e.g.
#   docker run --rm -e GITHUB_ACTOR -e GITHUB_TOKEN \
#       -v "$PWD:/src" -w /src \
#       -v /path/to/apkm.apkm:/app.apkm:ro \
#       -e GLOBOTV_APKM=/app.apkm mpb-dev tools/dev.sh verify

FROM debian:trixie-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends ca-certificates curl unzip python3 \
 && rm -rf /var/lib/apt/lists/*

ENV TOOLS_DIR=/opt/morphe-tools
COPY tools/bootstrap.sh /tmp/bootstrap.sh
RUN bash /tmp/bootstrap.sh && rm /tmp/bootstrap.sh

ENV JAVA_HOME=/opt/morphe-tools/jdk \
    ANDROID_HOME=/opt/morphe-tools/android-sdk \
    PATH=/opt/morphe-tools/jadx/bin:/opt/morphe-tools/apktool:$PATH

WORKDIR /src
CMD ["tools/dev.sh", "verify"]
