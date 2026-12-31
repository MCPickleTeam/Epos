#!/usr/bin/env bash
set -euo pipefail

prop() { sed -n "s/^$1=//p" gradle.properties | tr -d '\r'; }

version="$(prop mod_version)"
minecraft="$(prop minecraft_version)"
neoforge="$(sed -n '/modId="neoforge"/,/versionRange/s/.*versionRange="\[\([^,]*\),.*/\1/p' src/main/templates/META-INF/neoforge.mods.toml)"
tag="${1:-v$version}"

if [ "$tag" != "v$version" ]; then
  echo "Tag $tag does not match mod_version $version in gradle.properties" >&2
  exit 1
fi

notes=".github/release_notes.md"
if ! grep -q "[^[:space:]]" "$notes" 2>/dev/null; then
  echo "Write $notes before the release" >&2
  exit 1
fi

mkdir -p build/release
printf 'Epos %s for Minecraft %s' "$version" "$minecraft" > build/release/title.txt
{
  tr -d "\r" < "$notes"
  printf "\n"
  printf '**Needs:** Minecraft %s, NeoForge %s or newer, Java 25.\n' "$minecraft" "$neoforge"
} > build/release/notes.md

if [ -f "build/libs/epos-$version.jar" ]; then
  cp "build/libs/epos-$version.jar" "build/release/epos-neoforge-$minecraft-$version.jar"
fi
