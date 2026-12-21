const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const ROOT_DIR = path.resolve(__dirname, '..', '..');
const LABELS_PATH = path.join(ROOT_DIR, '.github/workflows/labels.yml');

// Missing files read as empty so each check fails with its own message. CRLF checkouts are normalised.
const read = (file) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').replace(/\r\n/g, '\n') : '');

const topLevelBlock = (content, key) => {
  const match = content.match(new RegExp(`^${key}:[^\\n]*\\n((?:[ \\t]+[^\\n]*\\n|[ \\t]*\\n)*)`, 'm'));
  return match ? match[1] : '';
};

test('Pull request labels workflow', async (t) => {
  const workflow = read(LABELS_PATH);

  await t.test('runs on pull requests, again whenever their labels change', () => {
    assert.ok(fs.existsSync(LABELS_PATH), '.github/workflows/labels.yml must exist');
    const on = topLevelBlock(workflow, 'on');
    assert.match(on, /^  pull_request:\n/m);
    assert.match(on, /types: \[opened, reopened, synchronize, labeled, unlabeled\]/);
    assert.doesNotMatch(workflow, /pull_request_target/, 'fork code never gets a write token here');
  });

  await t.test('only reads pull requests', () => {
    assert.equal(topLevelBlock(workflow, 'permissions').trim(), 'pull-requests: read');
  });

  await t.test('reads the labels the pull request has now, not the copy saved in the event', () => {
    assert.doesNotMatch(workflow, /event\.pull_request\.labels/, 'a re-run gets the same event again, from before the label was added');
    assert.match(workflow, /gh api "repos\/\$REPO\/pulls\/\$PR"/, 'the labels are read from GitHub when the job runs');
  });

  // The step's script, run as Actions runs it (bash -e), with gh stubbed to print the label names.
  const script = workflow.match(/^        run: \|\n((?:          [^\n]*\n|[ \t]*\n)*)/m);
  const check = (gh) => spawnSync('bash', ['-ec', `gh() { ${gh}; }\n${script[1].replace(/^ {10}/gm, '')}`], {
    env: { ...process.env, REPO: 'owner/app', PR: '7' },
    encoding: 'utf8',
  });
  const withLabels = (...names) => check(names.length ? `printf '%s\\n' ${names.join(' ')}` : 'true');

  await t.test('passes with exactly one of the four labels, whatever else is on the pull request', () => {
    for (const label of ['feature', 'fix', 'dependencies', 'chore']) assert.equal(withLabels(label).status, 0, label);
    assert.equal(withLabels('fix', 'shipped-in-patch').status, 0, 'other labels do not count');
  });

  await t.test('fails with none or two of them, and names the four', () => {
    for (const [names, count] of [[[], 0], [['shipped-in-patch'], 0], [['feature', 'fix'], 2]]) {
      const result = withLabels(...names);
      assert.equal(result.status, 1, `${count} labels must fail`);
      assert.match(result.stdout, new RegExp(`::error::.*feature, fix, dependencies or chore \\(this one has ${count}\\)`));
    }
  });

  await t.test('fails and says so when GitHub does not answer, rather than counting no labels', () => {
    const result = check('return 1');
    assert.equal(result.status, 1);
    assert.match(result.stdout, /::error::Couldn't read the pull request's labels/);
    assert.doesNotMatch(result.stdout, /this one has/);
  });

  await t.test('uses no third-party action', () => {
    assert.doesNotMatch(workflow, /^\s*(?:-\s*)?uses:/m, 'gh is on the runner already');
  });
});
