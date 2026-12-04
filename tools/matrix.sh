#!/usr/bin/env bash
# matrix.sh — produce the signed device-build set for Globoplay.
# Called through `tools/dev.sh matrix [name|all]`; all inputs come from dev.sh's
# environment (see its header): GLOBOTV_APKM, MORPHE_MPP, MORPHE_CLI,
# MORPHE_KEYSTORE, MORPHE_KS_PASS, MORPHE_KS_ALIAS, TRUST_CA_CERT, OUT_DIR,
# JAVA_HOME. Each build lands in $OUT_DIR/device/<name>/ with the APK, patch.log,
# result.json, cmdline.txt and exitcode.txt.
set -u

BASE="$OUT_DIR/device"
KS="${MORPHE_KEYSTORE:?set MORPHE_KEYSTORE to the signing keystore}"
KSP="${MORPHE_KS_PASS:?set MORPHE_KS_PASS to the keystore password}"
KSA="${MORPHE_KS_ALIAS:-morphe}"
CA="${TRUST_CA_CERT:-}"

run() {
  local name="$1" out="$2"; shift 2
  local dir="$BASE/$name"
  mkdir -p "$dir"
  local args=(
    "$JAVA_HOME/bin/java" -jar "$CLI" patch "$GLOBOTV_APKM"
    -p "$MPP"
    --keystore "$KS"
    --keystore-password="$KSP"
    --keystore-entry-alias="$KSA"
    --keystore-entry-password="$KSP"
    -t "$dir/tmp"
    -r "$dir/result.json"
    -o "$dir/$out"
    "$@"
  )
  {
    printf '"%s" -jar "%s" patch "%s" -p "%s" \\\n' "$JAVA_HOME/bin/java" "$CLI" "$GLOBOTV_APKM" "$MPP"
    printf '  --keystore "%s" --keystore-password=*** --keystore-entry-alias="%s" --keystore-entry-password=*** \\\n' "$KS" "$KSA"
    printf '  -t "%s" -r "%s" -o "%s" \\\n' "$dir/tmp" "$dir/result.json" "$dir/$out"
    printf '  %q' "$@"
    printf '\n'
  } > "$dir/cmdline.txt"
  "${args[@]}" > "$dir/patch.log" 2>&1
  local ec=$?
  echo "$ec" > "$dir/exitcode.txt"
  echo "[$name] exit=$ec"
}

case "${1:-all}" in
  clone-trust-ca-only)
    [ -n "$CA" ] || { echo "TRUST_CA_CERT not set" >&2; exit 1; }
    run clone-trust-ca-only globoplay-clone-trust-ca-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Inspecionar tráfego do app (para desenvolvedores)" -O caCertificate="$CA" ;;
  clone-all-defaults)
    run clone-all-defaults globoplay-clone-all-defaults.apk -e "Instalar uma cópia do Globoplay" ;;
  clone-all-defaults-trust-ca)
    [ -n "$CA" ] || { echo "TRUST_CA_CERT not set" >&2; exit 1; }
    run clone-all-defaults-trust-ca globoplay-clone-all-defaults-trust-ca.apk -e "Instalar uma cópia do Globoplay" -e "Inspecionar tráfego do app (para desenvolvedores)" -O caCertificate="$CA" ;;
  clone-all-defaults-no-plugin-filter)
    run clone-all-defaults-no-plugin-filter globoplay-clone-all-defaults-no-plugin-filter.apk -e "Instalar uma cópia do Globoplay" -e "Bloquear rastreamento e relatórios de uso" -O blockPlayerPlugins=false ;;
  clone-all-defaults-region-rj)
    run clone-all-defaults-region-rj globoplay-clone-defaults-rj.apk -e "Instalar uma cópia do Globoplay" -e "Escolher região" -O region=-22.9068,-43.1729 ;;
  clone-all-defaults-region-rj-trust-ca)
    [ -n "$CA" ] || { echo "TRUST_CA_CERT not set" >&2; exit 1; }
    run clone-all-defaults-region-rj-trust-ca globoplay-clone-defaults-rj-trust-ca.apk -e "Instalar uma cópia do Globoplay" -e "Escolher região" -O region=-22.9068,-43.1729 -e "Inspecionar tráfego do app (para desenvolvedores)" -O caCertificate="$CA" ;;
  clone-live-ad-insertion-only-trust-ca)
    [ -n "$CA" ] || { echo "TRUST_CA_CERT not set" >&2; exit 1; }
    run clone-live-ad-insertion-only-trust-ca globoplay-clone-live-ad-insertion-only-trust-ca.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Impedir anúncios inseridos ao vivo" -e "Escolher região" -O region=-22.9068,-43.1729 -e "Inspecionar tráfego do app (para desenvolvedores)" -O caCertificate="$CA" ;;
  clone-telemetry-only)
    run clone-telemetry-only globoplay-clone-telemetry-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Bloquear rastreamento e relatórios de uso" ;;
  clone-hide-ads-only)
    run clone-hide-ads-only globoplay-clone-hide-ads-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Remover anúncios" ;;
  clone-screensaver-only)
    run clone-screensaver-only globoplay-clone-screensaver-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Desativar a proteção de tela" ;;
  clone-shoppable-only)
    run clone-shoppable-only globoplay-clone-shoppable-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Ocultar vitrines de produtos" ;;
  clone-polls-only)
    run clone-polls-only globoplay-clone-polls-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Ocultar enquetes" ;;
  clone-set-region-only)
    run clone-set-region-only globoplay-clone-set-region-only.apk --exclusive -e "Instalar uma cópia do Globoplay" -e "Escolher região" ;;
  all-defaults-trust-ca)
    [ -n "$CA" ] || { echo "TRUST_CA_CERT not set" >&2; exit 1; }
    run all-defaults-trust-ca globoplay-all-defaults-trust-ca.apk -e "Inspecionar tráfego do app (para desenvolvedores)" -O caCertificate="$CA" ;;
  all-defaults)
    run all-defaults globoplay-all-defaults.apk ;;
  all)
    "$0" clone-trust-ca-only
    "$0" clone-all-defaults
    "$0" clone-all-defaults-trust-ca
    "$0" clone-all-defaults-no-plugin-filter
    "$0" clone-all-defaults-region-rj
    "$0" clone-all-defaults-region-rj-trust-ca
    "$0" clone-live-ad-insertion-only-trust-ca
    "$0" clone-telemetry-only
    "$0" clone-hide-ads-only
    "$0" clone-screensaver-only
    "$0" clone-shoppable-only
    "$0" clone-polls-only
    "$0" clone-set-region-only
    "$0" all-defaults-trust-ca
    "$0" all-defaults
    ;;
  *)
    echo "unknown build: $1" >&2; exit 1 ;;
esac
