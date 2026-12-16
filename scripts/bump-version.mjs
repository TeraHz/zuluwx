#!/usr/bin/env node

/**
 * Atomically bumps ZuluWx single-source version metadata in version.properties.
 *
 * Encodes VERSION_CODE using reversible Mmmpp encoding (major * 10000 + minor * 100 + patch)
 * while guaranteeing strict monotonic increment on every bump.
 *
 * Usage:
 *   node scripts/bump-version.mjs [patch|minor|major|<x.y.z>]
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const VERSION_PROPS_PATH = path.resolve(__dirname, '../version.properties');

const SEMVER_REGEX = /^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/;
const BUMP_TYPES = new Set(['major', 'minor', 'patch']);

const arg = process.argv[2] || 'patch';
if (!BUMP_TYPES.has(arg) && !SEMVER_REGEX.test(arg)) {
  console.error(
    `Invalid version bump argument: "${arg}".\nUsage: node scripts/bump-version.mjs [patch|minor|major|<x.y.z>]`
  );
  process.exit(1);
}

if (!fs.existsSync(VERSION_PROPS_PATH)) {
  console.error(`Missing version.properties at ${VERSION_PROPS_PATH}`);
  process.exit(1);
}

const raw = fs.readFileSync(VERSION_PROPS_PATH, 'utf8');
const nameMatch = raw.match(/^VERSION_NAME=(.+)$/m);
const codeMatch = raw.match(/^VERSION_CODE=(\d+)$/m);

if (!nameMatch || !codeMatch) {
  console.error('Malformed version.properties: expected VERSION_NAME and VERSION_CODE keys.');
  process.exit(1);
}

const currentVersion = nameMatch[1].trim();
const currentCode = Number(codeMatch[1]);
const baseParts = currentVersion.split('-')[0].split('.').map(Number);

if (baseParts.length !== 3 || baseParts.some((n) => !Number.isInteger(n) || n < 0)) {
  console.error(`Current VERSION_NAME "${currentVersion}" is not valid semver.`);
  process.exit(1);
}

let nextVersion;
if (SEMVER_REGEX.test(arg)) {
  nextVersion = arg;
} else {
  let [major, minor, patch] = baseParts;
  if (arg === 'major') {
    major += 1;
    minor = 0;
    patch = 0;
  } else if (arg === 'minor') {
    minor += 1;
    patch = 0;
  } else {
    patch += 1;
  }
  nextVersion = `${major}.${minor}.${patch}`;
}

const [nextMajor, nextMinor, nextPatch] = nextVersion.split('-')[0].split('.').map(Number);
const encodedCode =
  nextMinor < 100 && nextPatch < 100
    ? nextMajor * 10000 + nextMinor * 100 + nextPatch
    : currentCode + 1;
const nextCode = Math.max(currentCode + 1, encodedCode);

const updated = `VERSION_NAME=${nextVersion}\nVERSION_CODE=${nextCode}\n`;
fs.writeFileSync(VERSION_PROPS_PATH, updated, 'utf8');

console.log(`Bumped ZuluWx version: ${currentVersion} (${currentCode}) -> ${nextVersion} (${nextCode})`);
