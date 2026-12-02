import assert from 'node:assert/strict';
import test from 'node:test';

test('directory tree reader resolves real tree SHAs and shares parent requests', async () => {
  const {createDirectoryTreeReader} = await import('./github-tree.mjs');
  const calls = [];
  const trees = {master: {tree: [{path: 'sprites', type: 'tree', sha: 'S'}]},
    S: {tree: [{path: 'icons', type: 'tree', sha: 'I'}]},
    I: {tree: [{path: '978.png', type: 'blob', sha: 'P'}]}};
  const read = createDirectoryTreeReader(async url => {calls.push(url); return trees[url.split('/').at(-1)];}, 'PokeAPI/sprites');
  const [a, b] = await Promise.all([read('sprites/icons'), read('sprites/icons')]);
  assert.deepEqual(a, b);
  assert.equal(a[0].path, 'sprites/icons/978.png');
  assert.equal(calls.length, 3);
  assert.ok(calls.every(url => !url.includes('master:')));
});

test('directory tree reader rejects missing directories and truncated indexes', async () => {
  const {createDirectoryTreeReader} = await import('./github-tree.mjs');
  await assert.rejects(createDirectoryTreeReader(async () => ({truncated: true, tree: []}), 'PokeAPI/sprites')('sprites'), /Incomplete/);
  await assert.rejects(createDirectoryTreeReader(async () => ({tree: []}), 'PokeAPI/sprites')('sprites'), /Missing directory/);
});
