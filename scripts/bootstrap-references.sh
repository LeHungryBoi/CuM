#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

git submodule sync --recursive
git submodule update --init --recursive

for reference in references/EdgeX references/XGesture; do
    if [[ ! -e "$reference/.git" ]]; then
        printf 'Reference submodule was not initialized: %s\n' "$reference" >&2
        exit 1
    fi
done

printf 'CuM reference repositories are ready.\n'
