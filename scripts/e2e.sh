#!/usr/bin/env bash

set -euo pipefail

if [ $# -lt 1 ]; then
  echo "usage: scripts/e2e.sh <nx-workspace> [libs-dir]" >&2
  exit 2
fi

workspace="$(cd "$1" && pwd -P)"
libs_dir="${2:-libs}"
repo="$(cd "$(dirname "$0")/.." && pwd -P)"
e2e_dir="$workspace/$libs_dir/e2e"
backup="$(mktemp -d)"
root_files=(tsconfig.base.json nx.json package.json package-lock.json .prettierignore)

if [ -e "$e2e_dir" ]; then
  echo "error: $e2e_dir already exists, remove it first" >&2
  exit 2
fi

for file in "${root_files[@]}"; do
  if [ -f "$workspace/$file" ]; then cp "$workspace/$file" "$backup/$file"; fi
done

restore_workspace() {
  rm -rf "$e2e_dir"
  for file in "${root_files[@]}"; do
    if [ -f "$backup/$file" ]; then cp "$backup/$file" "$workspace/$file"; fi
  done
  rm -rf "$backup"
}
trap restore_workspace EXIT

step() {
  printf '\n=== %s\n' "$1"
}

step "generate every library type through the plugin"
"$repo/gradlew" -p "$repo" test --rerun --tests 'com.ngscaffolder.e2e.*' \
  -PnxWorkspace="$workspace" -PnxLibsDir="$libs_dir" --console=plain

cd "$workspace"
nx_bin="node_modules/nx/$(node -p "require('./node_modules/nx/package.json').bin.nx")"
projects="$(node -p "
  const fs = require('fs');
  fs.readdirSync('$libs_dir/e2e')
    .map(lib => JSON.parse(fs.readFileSync('$libs_dir/e2e/' + lib + '/project.json', 'utf8')).name)
    .join(',')
")"
existing_project="$(NX_DAEMON=false node "$nx_bin" show projects --with-target=lint --json | node -p "
  const generated = '$projects'.split(',');
  JSON.parse(require('fs').readFileSync(0, 'utf8')).find(project => !generated.includes(project)) || ''
")"
publishable="$(node -p "JSON.parse(require('fs').readFileSync('$libs_dir/e2e/badge-ui/project.json', 'utf8')).name")"

step "test: $projects"
NX_DAEMON=false node "$nx_bin" run-many -t test --projects="$projects" --skip-nx-cache

step "build the buildable libraries"
NX_DAEMON=false node "$nx_bin" run-many -t build --projects="$projects" --skip-nx-cache

# On Nx 24, the package.json that Nx writes for a publishable library fails its own @nx/dependency-checks rule.
step "lint, without the publishable library"
if [ -n "$existing_project" ] && ! NX_DAEMON=false node "$nx_bin" lint "$existing_project" --skip-nx-cache > /dev/null 2>&1; then
  echo "skipped: lint already fails for $existing_project, a project this run did not create"
else
  NX_DAEMON=false node "$nx_bin" run-many -t lint --projects="$projects" --exclude="$publishable" --skip-nx-cache
fi

step "type-check the generated sources"
for lib in "$libs_dir"/e2e/*/; do
  echo "tsc --noEmit -p ${lib}tsconfig.lib.json"
  node node_modules/typescript/bin/tsc --noEmit -p "${lib}tsconfig.lib.json"
done

step "end-to-end run passed"
