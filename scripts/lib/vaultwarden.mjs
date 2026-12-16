import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const AGENT_VAULT_KEYCHAIN = path.join(os.homedir(), 'Library', 'Keychains', 'agent-vault.keychain-db');
const PLAY_SA_VAULT_ITEM = 'Google Play Service Account (guanaco-developer)';

function buildToolEnv(extra = {}) {
  const basePath = process.env.PATH || '/usr/bin:/bin';
  return {
    ...process.env,
    PATH: `/opt/homebrew/bin:/usr/local/bin:${basePath}`,
    ...extra,
  };
}

export function isAgentVaultUnlocked() {
  if (process.platform !== 'darwin' || !fs.existsSync(AGENT_VAULT_KEYCHAIN)) {
    return false;
  }
  const swiftCheck = `
    import Foundation
    import Security
    var kc: SecKeychain?
    let path = ("~/Library/Keychains/agent-vault.keychain-db" as NSString).expandingTildeInPath
    if SecKeychainOpen(path, &kc) == errSecSuccess, let kc = kc {
      var status: SecKeychainStatus = 0
      if SecKeychainGetStatus(kc, &status) == errSecSuccess &&
         (status & SecKeychainStatus(kSecUnlockStateStatus)) != 0 {
        print("true")
      }
    }
  `;
  try {
    const out = execFileSync('swift', ['-e', swiftCheck], {
      encoding: 'utf8',
      env: buildToolEnv(),
      stdio: ['ignore', 'pipe', 'ignore'],
    }).trim();
    return out === 'true';
  } catch {
    return false;
  }
}

export function readVaultwardenItemFields(itemName) {
  if (process.platform !== 'darwin' || !fs.existsSync(AGENT_VAULT_KEYCHAIN)) {
    return null;
  }
  if (!isAgentVaultUnlocked()) {
    throw new Error(
      '~/Library/Keychains/agent-vault.keychain-db is locked. Unlock it first with: security unlock-keychain ~/Library/Keychains/agent-vault.keychain-db'
    );
  }

  let masterPassword = '';
  try {
    masterPassword = execFileSync(
      'security',
      ['find-generic-password', '-s', 'bw_master_password', '-a', 'dev@geodar.com', '-w', AGENT_VAULT_KEYCHAIN],
      { encoding: 'utf8', env: buildToolEnv(), stdio: ['ignore', 'pipe', 'ignore'] }
    ).trim();
  } catch {
    return null;
  }
  if (!masterPassword) return null;

  let session = '';
  try {
    session = execFileSync('bw', ['unlock', '--passwordenv', 'BW_PASS', '--raw'], {
      encoding: 'utf8',
      env: buildToolEnv({ BW_PASS: masterPassword }),
      stdio: ['ignore', 'pipe', 'ignore'],
    }).trim();
    masterPassword = '';

    const itemRaw = execFileSync('bw', ['get', 'item', itemName, '--session', session], {
      encoding: 'utf8',
      env: buildToolEnv(),
      stdio: ['ignore', 'pipe', 'ignore'],
    });
    const parsed = JSON.parse(itemRaw);
    const fields = {};
    for (const f of parsed.fields || []) {
      if (f && f.name) {
        fields[f.name] = f.value ?? '';
      }
    }
    return fields;
  } finally {
    masterPassword = '';
    session = '';
    try {
      execFileSync('bw', ['lock'], {
        env: buildToolEnv(),
        stdio: ['ignore', 'ignore', 'ignore'],
      });
    } catch {
      // Ignore lock cleanup errors
    }
  }
}

export function loadPlayServiceAccountFromVaultOrFile(fallbackFilePath) {
  if (process.env.PLAY_SERVICE_ACCOUNT_PATH) {
    const explicitPath = path.resolve(process.cwd(), process.env.PLAY_SERVICE_ACCOUNT_PATH);
    return fs.existsSync(explicitPath) ? { keyFile: explicitPath } : null;
  }

  const fields = readVaultwardenItemFields(PLAY_SA_VAULT_ITEM);
  const b64 = fields?.PLAY_SERVICE_ACCOUNT_BASE64;
  if (b64) {
    const jsonStr = b64.trim().startsWith('{')
      ? b64.trim()
      : Buffer.from(b64.trim(), 'base64').toString('utf8');
    return { credentials: JSON.parse(jsonStr) };
  }

  if (fallbackFilePath && fs.existsSync(fallbackFilePath)) {
    return { keyFile: fallbackFilePath };
  }
  return null;
}
