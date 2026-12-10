const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const ROOT_DIR = path.resolve(__dirname, '..', '..');
const SCRIPT = '.github/scripts/version-sync.sh';
const WORKFLOW_PATH = path.join(ROOT_DIR, '.github/workflows/version-sync.yml');

// Missing files read as empty so each check fails with its own message. CRLF checkouts are normalised.
const read = (file) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').replace(/\r\n/g, '\n') : '');

// Text of a top-level YAML key's block, up to the next top-level key.
const topLevelBlock = (content, key) => {
  const match = content.match(new RegExp(`^${key}:[^\\n]*\\n((?:[ \\t]+[^\\n]*\\n|[ \\t]*\\n)*)`, 'm'));
  return match ? match[1] : '';
};

const usesRefs = (workflow) => [...workflow.matchAll(/^\s*(?:-\s*)?uses:\s*["']?([^\s"'#]+)/gm)].map((m) => m[1]);

// The tags as version-sync.yml pipes them in: `git ls-remote --tags origin 'refs/tags/v*'` lines.
const lsRemote = (tags) => tags.map((tag, i) => `${String(i).padStart(40, '0')}\trefs/tags/${tag}\n`).join('');

// Runs the check for master's app.version, with the repository's tags on stdin.
const check = (version, tags) =>
  spawnSync('bash', [SCRIPT, version], { cwd: ROOT_DIR, input: lsRemote(tags), encoding: 'utf8' });

const passes = (version, tags) => {
  const run = check(version, tags);
  assert.equal(run.status, 0, `${SCRIPT} ${version} must pass (stdout: ${run.stdout}, stderr: ${run.stderr})`);
};

const fails = (version, tags) => {
  const run = check(version, tags);
  assert.equal(run.status, 1, `${SCRIPT} ${version} must fail (stdout: ${run.stdout}, stderr: ${run.stderr})`);
  return run.stdout;
};

test('Master carries the latest released version', async (t) => {
  await t.test('GIVEN 0.6.0 is the last release WHEN master is on 0.6.0 THEN the check passes', () => {
    passes('0.6.0', ['v0.5.4', 'v0.5.5', 'v0.6.0']);
  });

  await t.test('GIVEN 0.6.0 is out WHEN master is still on 0.5.5 THEN the check fails and says to open the sync pull request', () => {
    const output = fails('0.5.5', ['v0.5.4', 'v0.5.5', 'v0.6.0']);
    assert.match(output, /^::error::/m, 'the failure is an error on the run');
    assert.match(output, /0\.5\.5/, 'it names master\'s version');
    assert.match(output, /v0\.6\.0/, 'it names the release master is behind');
    assert.match(output, /sync pull request/, 'it says what to do');
  });

  await t.test('GIVEN the patch 0.6.1 is out WHEN master is on 0.6.0 THEN the check fails', () => {
    assert.match(fails('0.6.0', ['v0.6.0', 'v0.6.1']), /v0\.6\.1/);
  });

  await t.test('GIVEN 0.10.0 is out WHEN master is on 0.9.3 THEN versions compare by number and the check fails', () => {
    assert.match(fails('0.9.3', ['v0.9.3', 'v0.10.0']), /v0\.10\.0/);
  });

  await t.test('GIVEN tags that are not versions WHEN master is on the last release THEN they are ignored', () => {
    passes('0.6.0', ['v0.6.0', 'v0.7.0-rc1', 'v1', 'app-v0.9.0']);
  });

  await t.test('GIVEN no release yet WHEN master names its first version THEN the check passes', () => {
    passes('0.1.0', []);
  });
});

test('A daily check catches a forgotten sync pull request', async (t) => {
  const workflow = read(WORKFLOW_PATH);

  await t.test('runs every day at 06:00 UTC and by hand, on nothing else', () => {
    assert.ok(fs.existsSync(WORKFLOW_PATH), '.github/workflows/version-sync.yml must exist');
    const on = topLevelBlock(workflow, 'on');
    assert.match(on, /^  schedule:\n    - cron: '0 6 \* \* \*'\n/m, 'daily at 06:00 UTC');
    assert.match(on, /^  workflow_dispatch:/m, 'startable by hand');
    assert.doesNotMatch(on, /push|pull_request/, 'a merge or a pull request starts nothing');
  });

  await t.test('only reads the repository and needs no secret', () => {
    assert.deepEqual(topLevelBlock(workflow, 'permissions').trim().split('\n').map((l) => l.trim()), ['contents: read']);
    assert.doesNotMatch(workflow, /^[ \t]+permissions:/m, 'no job asks for more');
    assert.doesNotMatch(workflow, /secrets\./);
    assert.doesNotMatch(workflow, /environment:/, 'never near the release keys');
  });

  await t.test("pipes the version tags into version-sync.sh with master's app.version", () => {
    assert.match(workflow, /^    runs-on: ubuntu-latest$/m);
    assert.match(workflow, /^    timeout-minutes: 5$/m);
    assert.match(workflow, /sed -n 's\/\^app\\\.version=\/\/p' gradle\.properties/, 'the version comes from gradle.properties');
    assert.ok(
      workflow.includes(`git ls-remote --tags origin 'refs/tags/v*' | bash .github/scripts/version-sync.sh "$version"`),
      'the version tags are piped into version-sync.sh',
    );
    assert.match(workflow, /set -o pipefail/, 'a failed ls-remote stops the run instead of reading as no tags');
  });

  await t.test('pins every action to a full commit SHA', () => {
    const refs = usesRefs(workflow).filter((ref) => !ref.startsWith('./'));
    assert.ok(refs.length >= 1, 'checkout');
    for (const ref of refs) {
      assert.match(ref, /@[0-9a-f]{40}$/, `"${ref}" must be pinned to a 40-character commit SHA`);
    }
  });
});
