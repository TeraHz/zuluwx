#!/usr/bin/env node

/**
 * Publish signed ZuluWx Android App Bundle (.aab) + R8 mapping.txt to Google Play Console.
 *
 * Enforces:
 *   1. Clean git working tree (git status --porcelain must be empty).
 *   2. All 3 timezone GitHub Actions CI checks on HEAD are completed & green.
 *
 * Usage:
 *   node scripts/publish-play-store.mjs [--track internal|alpha|beta|production] [--aab path/to/bundle.aab] [--notes "Release notes"]
 */

import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT_DIR = path.resolve(__dirname, '..');
const PUBLISHER_TOOL_DIR = path.join(ROOT_DIR, 'tools', 'play-publisher');

function loadGoogleApis() {
  const pkgNodeModules = path.join(PUBLISHER_TOOL_DIR, 'node_modules');
  if (!fs.existsSync(pkgNodeModules)) {
    console.log('Installing isolated Play Publisher dependencies in tools/play-publisher/...');
    execFileSync('npm', ['install', '--no-audit', '--no-fund'], {
      cwd: PUBLISHER_TOOL_DIR,
      stdio: 'inherit',
    });
  }
  const requireFromTool = createRequire(path.join(PUBLISHER_TOOL_DIR, 'package.json'));
  const { androidpublisher } = requireFromTool('@googleapis/androidpublisher');
  const { GoogleAuth } = requireFromTool('google-auth-library');
  return { androidpublisher, GoogleAuth };
}

function readVersionProps() {
  const raw = fs.readFileSync(path.join(ROOT_DIR, 'version.properties'), 'utf8');
  const versionName = raw.match(/^VERSION_NAME=(.+)$/m)?.[1]?.trim();
  const versionCode = Number(raw.match(/^VERSION_CODE=(\d+)$/m)?.[1]);
  if (!versionName || !Number.isInteger(versionCode)) {
    throw new Error('Invalid version.properties');
  }
  return { versionName, versionCode };
}

const PACKAGE_NAME = 'com.geodar.zuluwx';
const GITHUB_REPO = 'TeraHz/zuluwx';
const VALID_TRACKS = new Set(['internal', 'alpha', 'beta', 'production']);

const CONFIG_SA_PATH = path.join(os.homedir(), '.config', 'zuluwx', 'play-service-account.json');
const REPO_SA_PATH = path.join(ROOT_DIR, 'play-service-account.json');
const AGENT_VAULT_KEYCHAIN = path.join(os.homedir(), 'Library', 'Keychains', 'agent-vault.keychain-db');
const SERVICE_ACCOUNT_PATH = process.env.PLAY_SERVICE_ACCOUNT_PATH
  ? path.resolve(process.cwd(), process.env.PLAY_SERVICE_ACCOUNT_PATH)
  : fs.existsSync(CONFIG_SA_PATH)
    ? CONFIG_SA_PATH
    : REPO_SA_PATH;

function loadPlayServiceAccountCredentials() {
  if (process.platform === 'darwin' && fs.existsSync(AGENT_VAULT_KEYCHAIN) && !process.env.PLAY_SERVICE_ACCOUNT_PATH) {
    for (const serviceName of ['zuluwx_play_service_account_json', 'google_play_service_account_json']) {
      try {
        const rawHexOrStr = execFileSync(
          'security',
          ['find-generic-password', '-s', serviceName, '-w', AGENT_VAULT_KEYCHAIN],
          { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }
        ).trim();
        if (rawHexOrStr) {
          const decoded = rawHexOrStr.startsWith('{')
            ? rawHexOrStr
            : Buffer.from(rawHexOrStr, 'base64').toString('utf8');
          return { credentials: JSON.parse(decoded) };
        }
      } catch {
        // Not stored under this service name; continue fallback
      }
    }
  }
  if (fs.existsSync(SERVICE_ACCOUNT_PATH)) {
    return { keyFile: SERVICE_ACCOUNT_PATH };
  }
  return null;
}

const { versionName, versionCode } = readVersionProps();
const DIST_AAB = path.join(ROOT_DIR, 'release-dist', `zuluwx-v${versionName}.aab`);
const GRADLE_AAB = path.join(ROOT_DIR, 'app', 'build', 'outputs', 'bundle', 'release', 'app-release.aab');

let track = 'internal';
let aabPath = fs.existsSync(DIST_AAB) ? DIST_AAB : GRADLE_AAB;
let releaseNotes = null;

const args = process.argv.slice(2);
for (let i = 0; i < args.length; i++) {
  const arg = args[i];
  if (arg === '--track') {
    const val = args[++i];
    if (!val || !VALID_TRACKS.has(val)) {
      console.error(`Invalid --track "${val || ''}". Expected internal|alpha|beta|production.`);
      process.exit(1);
    }
    track = val;
  } else if (arg === '--aab') {
    const val = args[++i];
    if (!val) {
      console.error('Missing path after --aab');
      process.exit(1);
    }
    aabPath = path.resolve(process.cwd(), val);
  } else if (arg === '--notes') {
    releaseNotes = args[++i] ?? '';
  } else {
    console.error(`Unknown argument: ${arg}`);
    process.exit(1);
  }
}

async function verifyCleanGitAndGreenCi() {
  if (process.env.GITHUB_ACTIONS === 'true') return;

  const dirty = execFileSync('git', ['status', '--porcelain'], { cwd: ROOT_DIR, encoding: 'utf8' }).trim();
  if (dirty) {
    console.error('\nRefusing to publish release from a dirty git working tree.');
    console.error('Commit and push your changes first so GitHub CI verifies the exact release commit.\n');
    process.exit(1);
  }

  const headSha = execFileSync('git', ['rev-parse', 'HEAD'], { cwd: ROOT_DIR, encoding: 'utf8' }).trim();
  console.log(`Verifying GitHub Actions 3-timezone CI status for commit ${headSha.slice(0, 7)}...`);

  const resp = await fetch(`https://api.github.com/repos/${GITHUB_REPO}/commits/${headSha}/check-runs`, {
    headers: {
      Accept: 'application/vnd.github+json',
      'User-Agent': 'zuluwx-release-gate',
    },
  });

  if (!resp.ok) {
    console.error(`Could not verify GitHub CI status for ${headSha} (HTTP ${resp.status}).`);
    console.error('Push HEAD to GitHub and wait for CI to pass before publishing.\n');
    process.exit(1);
  }

  const data = await resp.json();
  const ciChecks = (data.check_runs || []).filter((c) =>
    String(c.name || '').startsWith('Lint & Unit Tests')
  );

  if (ciChecks.length < 3) {
    console.error(`Expected 3 timezone CI checks on ${headSha.slice(0, 7)}, found ${ciChecks.length}.`);
    process.exit(1);
  }

  const failed = ciChecks.filter((c) => c.status !== 'completed' || c.conclusion !== 'success');
  if (failed.length > 0) {
    console.error('Refusing to publish — GitHub CI checks are not green:');
    for (const c of failed) {
      console.error(`  - ${c.name}: status=${c.status}, conclusion=${c.conclusion}`);
    }
    process.exit(1);
  }

  console.log(`✓ All ${ciChecks.length} timezone CI checks passed for ${headSha.slice(0, 7)}.`);
}

async function main() {
  console.log('=== ZuluWx Google Play Publisher ===');
  await verifyCleanGitAndGreenCi();

  const authSource = loadPlayServiceAccountCredentials();
  if (!authSource) {
    console.error(
      `Missing Google Play Service Account credentials in agent-vault.keychain-db ('google_play_service_account_json') or ${SERVICE_ACCOUNT_PATH}`
    );
    process.exit(1);
  }
  if (!fs.existsSync(aabPath)) {
    console.error(`Missing signed App Bundle (.aab) at ${aabPath}. Run ./scripts/build-release.sh first.`);
    process.exit(1);
  }

  const { androidpublisher, GoogleAuth } = loadGoogleApis();
  const auth = new GoogleAuth({
    ...authSource,
    scopes: ['https://www.googleapis.com/auth/androidpublisher'],
  });
  const publisher = androidpublisher({ version: 'v3', auth });

  console.log(`App:     ${PACKAGE_NAME}`);
  console.log(`Version: v${versionName} (versionCode ${versionCode})`);
  console.log(`Track:   ${track}`);
  console.log(`Bundle:  ${aabPath}`);

  const { data: edit } = await publisher.edits.insert({ packageName: PACKAGE_NAME });
  const editId = edit.id;

  const bundlesRes = await publisher.edits.bundles.list({ editId, packageName: PACKAGE_NAME });
  const existingCodes = (bundlesRes.data.bundles || []).map((b) => Number(b.versionCode));

  if (existingCodes.includes(versionCode)) {
    console.log(`Bundle versionCode ${versionCode} already exists in Play Console; reusing.`);
  } else {
    console.log('Uploading .aab bundle...');
    await publisher.edits.bundles.upload({
      editId,
      packageName: PACKAGE_NAME,
      media: {
        mimeType: 'application/octet-stream',
        body: fs.createReadStream(aabPath),
      },
    });
  }

  const mappingPath = path.join(ROOT_DIR, 'app', 'build', 'outputs', 'mapping', 'release', 'mapping.txt');
  if (fs.existsSync(mappingPath)) {
    console.log('Uploading R8 deobfuscation mapping.txt...');
    await publisher.edits.deobfuscationfiles.upload({
      editId,
      packageName: PACKAGE_NAME,
      apkVersionCode: versionCode,
      deobfuscationFileType: 'proguard',
      media: {
        mimeType: 'application/octet-stream',
        body: fs.createReadStream(mappingPath),
      },
    });
  }

  const assignTrack = async (status) => {
    const release = {
      name: `v${versionName}`,
      versionCodes: [String(versionCode)],
      status,
    };
    if (releaseNotes) {
      release.releaseNotes = [{ language: 'en-US', text: releaseNotes }];
    }
    await publisher.edits.tracks.update({
      editId,
      packageName: PACKAGE_NAME,
      track,
      requestBody: { releases: [release] },
    });
  };

  try {
    await assignTrack('completed');
    await publisher.edits.commit({ editId, packageName: PACKAGE_NAME });
  } catch (err) {
    const msg = err.response?.data?.error?.message || err.message || '';
    if (msg.toLowerCase().includes('draft')) {
      console.log('App is in draft state; assigning as draft and committing...');
      await assignTrack('draft');
      await publisher.edits.commit({ editId, packageName: PACKAGE_NAME });
    } else {
      throw err;
    }
  }

  console.log(`✓ Published ZuluWx v${versionName} (${versionCode}) to Google Play "${track}" track.`);
}

main().catch((err) => {
  console.error('Google Play publish failed:', err.response?.data?.error || err.message || err);
  process.exit(1);
});
