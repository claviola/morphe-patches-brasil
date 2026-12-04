# Development environment

Reproducible setup: `tools/bootstrap.sh` installs every tool this repo needs
(JDK 21, Android cmdline-tools + build-tools + platform, apktool, jadx,
Morphe CLI) under `~/.local/share/morphe-tools`, each pinned by version and
verified by checksum. Works on macOS and x86_64 Linux; installs nothing outside
that directory and uses no system package manager. `tools/bootstrap.sh --check`
verifies an existing install.

```
tools/bootstrap.sh          # one-time setup
tools/dev.sh build          # compile the patch bundle
tools/dev.sh verify         # build + apply all defaults + decode + check sites
tools/dev.sh apply          # only apply
tools/dev.sh decode         # only apktool-decode the last output
tools/dev.sh matrix [name]  # signed device builds (tools/matrix.sh)
```

Everything lands in `out/` (gitignored). Inputs come from the environment —
never from files in the repo:

| Variable | Needed for | Default |
|---|---|---|
| `GITHUB_ACTOR` + `GITHUB_TOKEN` | `build` (Gradle needs `read:packages`) | — |
| `GLOBOTV_APKM` | `apply`, `verify`, `matrix`: the app file | — |
| `MORPHE_KEYSTORE` | `matrix`: signing keystore | — |
| `MORPHE_KS_PASS` / `MORPHE_KS_ALIAS` | `matrix` | `Morphe` / `morphe` |
| `TRUST_CA_CERT` | `matrix` builds with a custom CA | — |
| `TOOLS_DIR`, `JAVA_HOME`, `ANDROID_HOME`, `MORPHE_CLI`, `MORPHE_MPP`, `APKTOOL_JAR`, `OUT_DIR` | overrides | see `dev.sh` |

`verify` checks the decoded output against `tools/verify-sites.txt`
(expected hook evidence per site, version-agnostic patterns) and prints one
`OK`/`FAIL` line per site; run it after touching fingerprints or hooks.

The `Containerfile` builds the same environment for Linux clean-runs
(`podman build` or `docker build -f Containerfile -t mpb-dev .`), mounting the
token, keystore and app file at run time.
