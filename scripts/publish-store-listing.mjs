#!/usr/bin/env node

/**
 * Syncs ZuluWx Google Play Store listing text, 1024x500 feature graphic,
 * phone screenshots, and 7-inch / 10-inch tablet screenshots.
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
const PACKAGE_NAME = 'com.geodar.zuluwx';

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
        // Fallback to next source
      }
    }
  }
  if (fs.existsSync(SERVICE_ACCOUNT_PATH)) {
    return { keyFile: SERVICE_ACCOUNT_PATH };
  }
  return null;
}

const LISTING_COPY_PATH = path.join(ROOT_DIR, 'assets', 'store_listing', 'listing_copy.md');
const FEATURE_GRAPHIC_PATH = path.join(ROOT_DIR, 'assets', 'store_listing', 'feature_graphic_1024x500.png');
const SCREENSHOTS_DIR = path.join(ROOT_DIR, 'docs', 'assets', 'screenshots');

const PHONE_SCREENSHOTS = [
  '01-weather-white.png',
  '02-weather-dark-compass.png',
  '03-decoder-oled.png',
  '04-trainer-drills.png',
  '05-settings-appearance.png',
];

const TABLET_SCREENSHOTS = [
  '06-tablet-split-dark.png',
  '07-tablet-taf-white.png',
];

function loadGoogleApis() {
  const pkgNodeModules = path.join(PUBLISHER_TOOL_DIR, 'node_modules');
  if (!fs.existsSync(pkgNodeModules)) {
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

export function parseListingCopy(markdown) {
  const blocks = [...markdown.matchAll(/```(?:text|markdown)?\n([\s\S]*?)```/g)].map((m) => m[1].trim());
  if (blocks.length < 3) {
    throw new Error(`Expected 3 fenced blocks in ${LISTING_COPY_PATH}, found ${blocks.length}`);
  }
  const [title, shortDescription, fullDescription] = blocks;
  if (title.length > 30) throw new Error(`Title exceeds 30 chars (${title.length}): "${title}"`);
  if (shortDescription.length > 80) throw new Error(`Short description exceeds 80 chars (${shortDescription.length})`);
  if (fullDescription.length > 4000) throw new Error(`Full description exceeds 4000 chars (${fullDescription.length})`);
  return { title, shortDescription, fullDescription };
}

async function replaceImages(publisher, { editId, language, imageType, filePaths }) {
  console.log(`Updating ${imageType} (${filePaths.length} image(s))...`);
  await publisher.edits.images.deleteall({
    packageName: PACKAGE_NAME,
    editId,
    language,
    imageType,
  });
  for (const fp of filePaths) {
    if (!fs.existsSync(fp)) throw new Error(`Missing store graphic: ${fp}`);
    await publisher.edits.images.upload({
      packageName: PACKAGE_NAME,
      editId,
      language,
      imageType,
      media: {
        mimeType: 'image/png',
        body: fs.createReadStream(fp),
      },
    });
  }
}

async function main() {
  const copy = parseListingCopy(fs.readFileSync(LISTING_COPY_PATH, 'utf8'));
  console.log(`Validated listing copy: Title (${copy.title.length}/30), Short (${copy.shortDescription.length}/80), Full (${copy.fullDescription.length}/4000)`);

  if (process.argv.includes('--validate-only')) {
    for (const fp of [
      FEATURE_GRAPHIC_PATH,
      ...PHONE_SCREENSHOTS.map((f) => path.join(SCREENSHOTS_DIR, f)),
      ...TABLET_SCREENSHOTS.map((f) => path.join(SCREENSHOTS_DIR, f)),
    ]) {
      if (!fs.existsSync(fp)) throw new Error(`Missing required store image: ${fp}`);
    }
    console.log('✓ All store listing text blocks and image assets exist and satisfy Google Play constraints.');
    return;
  }

  const authSource = loadPlayServiceAccountCredentials();
  if (!authSource) {
    console.error(
      `Service account credentials not found in agent-vault.keychain-db ('google_play_service_account_json') or ${SERVICE_ACCOUNT_PATH}`
    );
    process.exit(1);
  }

  const { androidpublisher, GoogleAuth } = loadGoogleApis();
  const auth = new GoogleAuth({
    ...authSource,
    scopes: ['https://www.googleapis.com/auth/androidpublisher'],
  });
  const publisher = androidpublisher({ version: 'v3', auth });
  const language = 'en-US';

  const { data: edit } = await publisher.edits.insert({ packageName: PACKAGE_NAME });
  const editId = edit.id;

  await publisher.edits.listings.update({
    packageName: PACKAGE_NAME,
    editId,
    language,
    requestBody: {
      language,
      title: copy.title,
      shortDescription: copy.shortDescription,
      fullDescription: copy.fullDescription,
    },
  });

  await replaceImages(publisher, { editId, language, imageType: 'featureGraphic', filePaths: [FEATURE_GRAPHIC_PATH] });
  await replaceImages(publisher, {
    editId,
    language,
    imageType: 'phoneScreenshots',
    filePaths: PHONE_SCREENSHOTS.map((f) => path.join(SCREENSHOTS_DIR, f)),
  });
  const tabletPaths = TABLET_SCREENSHOTS.map((f) => path.join(SCREENSHOTS_DIR, f));
  await replaceImages(publisher, { editId, language, imageType: 'sevenInchScreenshots', filePaths: tabletPaths });
  await replaceImages(publisher, { editId, language, imageType: 'tenInchScreenshots', filePaths: tabletPaths });

  try {
    await publisher.edits.commit({ packageName: PACKAGE_NAME, editId });
  } catch (err) {
    const msg = err.response?.data?.error?.message || err.message || '';
    if (msg.includes('changesNotSentForReview')) {
      await publisher.edits.commit({ packageName: PACKAGE_NAME, editId, changesNotSentForReview: true });
    } else {
      throw err;
    }
  }

  console.log('✓ Successfully updated Google Play Store listing and screenshots.');
}

main().catch((err) => {
  console.error('Store listing sync failed:', err.response?.data?.error || err.message || err);
  process.exit(1);
});
