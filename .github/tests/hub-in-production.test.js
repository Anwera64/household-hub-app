const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const ROOT_DIR = path.resolve(__dirname, '..', '..');
const SCRIPT = '.github/scripts/hub-in-production.sh';

// Runs the script with the contract repository's release tags on stdin, one per line, as release.yml
// pipes them in from `gh release list`.
const pick = (tags) => spawnSync('bash', [SCRIPT], { cwd: ROOT_DIR, input: tags.map((tag) => `${tag}\n`).join(''), encoding: 'utf8' });

test('An app release is checked against the hub in production: the highest hub version with a contract', async (t) => {
  await t.test('GIVEN the hub contracts of 0.6.1 0.9.3 and 0.10.0 beside the rolling latest WHEN the release picks one THEN it is v0.10.0', () => {
    const run = pick(['latest', 'v0.9.3', 'v0.10.0', 'v0.6.1']);
    assert.equal(run.status, 0, `${SCRIPT} must exit 0 (stderr: ${run.stderr})`);
    assert.equal(run.stdout.trim(), 'v0.10.0');
  });

  await t.test('GIVEN tags that are not versions WHEN the release picks one THEN they are ignored', () => {
    const run = pick(['v0.6.1', 'v0.7.0-rc1', 'v1.0', 'vnext', 'latest']);
    assert.equal(run.status, 0, `${SCRIPT} must exit 0 (stderr: ${run.stderr})`);
    assert.equal(run.stdout.trim(), 'v0.6.1');
  });

  await t.test('GIVEN only the rolling latest WHEN the release picks one THEN it stops and says a hub version contract is missing', () => {
    const run = pick(['latest']);
    assert.equal(run.status, 1);
    assert.equal(run.stdout, '');
    assert.match(run.stderr, /no hub version has a contract/i);
    assert.match(run.stderr, /household-hub-contract/);
  });
});
