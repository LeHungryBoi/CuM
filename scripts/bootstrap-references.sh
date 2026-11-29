#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

references=(
    references/EdgeX
    references/XGesture
    references/libxposed-api
    references/libxposed-service
    references/libxposed-example
    references/libxposed-helper
    references/Vector/framework
)

git submodule sync -- "${references[@]}"
git submodule update --init "${references[@]}"

for reference in "${references[@]}"; do
    if [[ ! -e "$reference/.git" ]]; then
        printf 'Reference submodule was not initialized: %s\n' "$reference" >&2
        exit 1
    fi
done

printf 'CuM reference repositories are ready. Vector nested native dependencies were intentionally not initialized.\n'
