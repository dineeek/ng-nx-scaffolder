#!/usr/bin/env bash

set -euo pipefail

if [ $# -lt 2 ]; then
  echo "usage: scripts/create-e2e-workspace.sh <nx-major> <target-dir>" >&2
  exit 2
fi

nx_major="$1"
target="$2"
options=(
  --preset=angular-monorepo --appName=demo --style=scss --bundler=esbuild --ssr=false
  --e2eTestRunner=none --nxCloud=skip --skipGit --interactive=false --pm=npm
)

if [ "$nx_major" -ge 24 ]; then
  options+=(--unitTestRunner=jest --linter=eslint --formatter=prettier --aiAgents=none --analytics=false)
fi

mkdir -p "$(dirname "$target")"
cd "$(dirname "$target")"
CI=true npx --yes "create-nx-workspace@$nx_major" "$(basename "$target")" "${options[@]}"

cd "$(basename "$target")"
angular_major="$(node -p "require('./node_modules/@angular/core/package.json').version.split('.')[0]")"
npm install --no-audit --no-fund -D "@ngrx/signals@$angular_major" "ng-packagr@$angular_major"
