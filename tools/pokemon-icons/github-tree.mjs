// GitHub's trees endpoint accepts tree refs/SHAs, not ref:path expressions.
export function createDirectoryTreeReader(fetchJson, repository, ref = 'master') {
  const cache = new Map();
  const tree = sha => {
    if (!cache.has(sha)) cache.set(sha, (async () => {
      const result = await fetchJson(`https://api.github.com/repos/${repository}/git/trees/${encodeURIComponent(sha)}`);
      if (result.truncated || !Array.isArray(result.tree)) throw new Error(`Incomplete sprite tree: ${sha}`);
      return result.tree;
    })());
    return cache.get(sha);
  };
  return async prefix => {
    let sha = ref;
    for (const segment of prefix.split('/')) {
      const entry = (await tree(sha)).find(row => row.type === 'tree' && row.path === segment);
      if (!entry) throw new Error(`Missing directory in sprite tree: ${prefix}`);
      sha = entry.sha;
    }
    return (await tree(sha)).map(row => ({...row, path: `${prefix}/${row.path}`}));
  };
}
