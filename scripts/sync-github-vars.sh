#!/usr/bin/env bash
# Sync KEY=VALUE pairs from a .env file into GitHub Actions variables via `gh`.
#
# Usage:
#   ./scripts/sync-github-vars.sh [path/to/.env] [ENVIRONMENT]
#   ./scripts/sync-github-vars.sh [path/to/.env] [--env ENVIRONMENT]
#
# Defaults:
#   .env path   = .env
#   environment = dev   (deploy job uses environment: dev)
#
# Repo-scoped vars (no environment):
#   ./scripts/sync-github-vars.sh .env --env ""
#   ./scripts/sync-github-vars.sh .env ""
#
# Notes:
#   - Skips blank lines and comments (#...).
#   - Supports optional `export ` prefix and simple single/double quotes.
#   - Each key is stored as EC2_<KEY> (skips double-prefix if already EC2_*).
#     Deploy forwards EC2_* vars to /etc/lms/app.env (both EC2_KEY and KEY).
#   - Overwrites existing variables with the same name.
#   - GitHub *variables* are not secret-masked; use `gh secret set` for secrets.

set -euo pipefail

ENV_FILE=".env"
GH_ENV="dev"
ENV_FILE_SET=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --env)
      GH_ENV="${2-}"
      shift 2
      ;;
    -h|--help)
      sed -n '2,22p' "$0"
      exit 0
      ;;
    *)
      if [[ "$ENV_FILE_SET" -eq 0 ]]; then
        ENV_FILE="$1"
        ENV_FILE_SET=1
      else
        # Second positional = GitHub environment name (e.g. `.env.dev dev`)
        GH_ENV="$1"
      fi
      shift
      ;;
  esac
done

if ! command -v gh >/dev/null 2>&1; then
  echo "error: gh CLI not found" >&2
  exit 1
fi

if [[ ! -f "$ENV_FILE" ]]; then
  echo "error: file not found: $ENV_FILE" >&2
  exit 1
fi

gh_set=(gh variable set)
if [[ -n "$GH_ENV" ]]; then
  gh_set+=(--env "$GH_ENV")
  echo "Syncing $ENV_FILE → GitHub environment '$GH_ENV' variables"
else
  echo "Syncing $ENV_FILE → GitHub repository variables"
fi

count=0
# Strip CR; allow `export KEY=VAL`; ignore comments/empties.
while IFS= read -r line || [[ -n "$line" ]]; do
  line="${line%$'\r'}"
  [[ -z "$line" || "$line" =~ ^[[:space:]]*# ]] && continue
  line="${line#"${line%%[![:space:]]*}"}"
  line="${line#"export "}"

  if [[ ! "$line" =~ ^([A-Za-z_][A-Za-z0-9_]*)=(.*)$ ]]; then
    echo "warn: skip unparseable line: $line" >&2
    continue
  fi

  key="${BASH_REMATCH[1]}"
  value="${BASH_REMATCH[2]}"

  # Trim surrounding quotes only when matching pair.
  if [[ "$value" =~ ^\"(.*)\"$ ]]; then
    value="${BASH_REMATCH[1]}"
  elif [[ "$value" =~ ^\'(.*)\'$ ]]; then
    value="${BASH_REMATCH[1]}"
  fi

  # Deploy only picks up EC2_* GitHub vars.
  if [[ "$key" != EC2_* ]]; then
    key="EC2_${key}"
  fi

  echo "  set $key"
  "${gh_set[@]}" "$key" --body "$value"
  count=$((count + 1))
done < "$ENV_FILE"

echo "Done. $count variable(s) set."
