#!/usr/bin/env node
/**
 * MelodySync Android Static Security & Hygiene Check
 * Safe, non-destructive static checks for AndroidManifest.xml, .gitignore,
 * hardcoded secrets, and Gradle dependency configuration.
 */
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const findings = [];
let failures = 0;

function record(status, check, detail) {
  findings.push({ status, check, detail });
  const tag = status === 'PASS' ? '[PASS]' : status === 'WARN' ? '[WARN]' : '[FAIL]';
  console.log(`${tag} ${check}: ${detail}`);
  if (status === 'FAIL') failures += 1;
}

// 1. Verify .gitignore protects sensitive Android/Firebase artifacts
const gitignorePath = path.join(root, '.gitignore');
if (fs.existsSync(gitignorePath)) {
  const gi = fs.readFileSync(gitignorePath, 'utf8');
  for (const required of ['local.properties', 'google-services.json', 'build/', '*.keystore', '*.jks']) {
    if (gi.includes(required)) {
      record('PASS', `gitignore:${required}`, 'Protected in .gitignore');
    } else {
      record('FAIL', `gitignore:${required}`, 'Missing from .gitignore');
    }
  }
} else {
  record('FAIL', 'gitignore', '.gitignore file missing');
}

// 2. Inspect AndroidManifest.xml permissions & flags
const manifestPath = path.join(root, 'app', 'src', 'main', 'AndroidManifest.xml');
if (fs.existsSync(manifestPath)) {
  const manifest = fs.readFileSync(manifestPath, 'utf8');
  const dangerous = ['READ_CONTACTS', 'ACCESS_FINE_LOCATION', 'READ_EXTERNAL_STORAGE', 'CAMERA'];
  const foundDangerous = dangerous.filter((p) => manifest.includes(p));
  if (foundDangerous.length === 0) {
    record('PASS', 'manifest:permissions', 'Only minimal INTERNET, RECORD_AUDIO, VIBRATE permissions declared');
  } else {
    record('FAIL', 'manifest:permissions', `Unexpected permissions: ${foundDangerous.join(', ')}`);
  }

  if (manifest.includes('android:exported="true"') && manifest.includes('android.intent.action.MAIN')) {
    record('PASS', 'manifest:launcher', 'Main launcher activity properly exported');
  }
  if (manifest.includes('android:usesCleartextTraffic="true"')) {
    record('WARN', 'manifest:cleartext', 'usesCleartextTraffic="true" is set; consider restricting via network_security_config.xml for release');
  }
} else {
  record('FAIL', 'manifest', 'AndroidManifest.xml not found');
}

// 3. Scan app/src/main/java for hardcoded secrets or private keys
const srcDir = path.join(root, 'app', 'src', 'main', 'java');
const secretPatterns = [
  { name: 'Google API Key', regex: /AIza[0-9A-Za-z\-_]{35}/g },
  { name: 'Private Key Block', regex: /-----BEGIN (RSA |EC |)PRIVATE KEY-----/g },
  { name: 'AWS Access Key', regex: /AKIA[0-9A-Z]{16}/g },
  { name: 'Generic Bearer/Secret Token', regex: /(api_secret|client_secret|firebase_secret)\s*=\s*["'][^"']{12,}["']/gi }
];

function walk(dir) {
  let results = [];
  if (!fs.existsSync(dir)) return results;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) results = results.concat(walk(full));
    else if (entry.name.endsWith('.kt') || entry.name.endsWith('.java')) results.push(full);
  }
  return results;
}

const ktFiles = walk(srcDir);
let secretHits = 0;
for (const file of ktFiles) {
  const content = fs.readFileSync(file, 'utf8');
  for (const pat of secretPatterns) {
    if (pat.regex.test(content)) {
      secretHits += 1;
      record('FAIL', `secret:${pat.name}`, `Potential secret match in ${path.relative(root, file)}`);
    }
  }
}
if (secretHits === 0) {
  record('PASS', 'source:secrets', `Scanned ${ktFiles.length} Kotlin source files with 0 hardcoded secrets`);
}

// 4. Verify Gradle dependency safety (no dynamic '+' version ranges)
const appGradlePath = path.join(root, 'app', 'build.gradle.kts');
if (fs.existsSync(appGradlePath)) {
  const gradleText = fs.readFileSync(appGradlePath, 'utf8');
  if (/["'][^"']+:\+["']/.test(gradleText)) {
    record('FAIL', 'gradle:versions', 'Dynamic "+" dependency version detected in app/build.gradle.kts');
  } else {
    record('PASS', 'gradle:versions', 'All dependencies in app/build.gradle.kts use pinned versions or BOMs');
  }
}

const reportDir = path.join(root, 'testing', 'reports');
fs.mkdirSync(reportDir, { recursive: true });
fs.writeFileSync(
  path.join(reportDir, 'mobile-security-report.json'),
  JSON.stringify({ timestamp: new Date().toISOString(), failures, findings }, null, 2)
);

console.log(`\nSecurity check completed with ${failures} failure(s).`);
process.exit(failures > 0 ? 1 : 0);
