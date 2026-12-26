// Workaround for a WebKit bug that leaves the site blank on Safari 27.2 (every iPhone browser): f32/f64
// arguments 0 and 1 become NaN in optimized JS-to-Wasm tail calls, which is how Skiko forwards its calls.
// A call inside try is never a tail call.
// https://bugs.webkit.org/show_bug.cgi?id=329421
// https://youtrack.jetbrains.com/issue/CMP-10986
// Delete this file once the Safari release with the fix is the one in use.
;(() => {
    const NAME = 'SafariTailCallWorkaround';
    const ACCESSOR = String.raw`loadedWasm\._(?:\.[\w$]+|\[(?:"[^"]*"|'[^']*')\])`;
    const FORWARDER = new RegExp(String.raw`\(\.\.\.([\w$]+)\)=>\(([\w$]+=${ACCESSOR})\)\(\.\.\.\1\)`, 'g');
    const ASSIGNMENT = new RegExp(`=${ACCESSOR}`, 'g');

    const apply = (compiler) => {
        if (compiler.options.mode !== 'production') return;
        const { Compilation, WebpackError, sources } = compiler.webpack;

        compiler.hooks.thisCompilation.tap(NAME, (compilation) => {
            const stage = Compilation.PROCESS_ASSETS_STAGE_OPTIMIZE_SIZE + 1;

            compilation.hooks.processAssets.tap({ name: NAME, stage }, (assets) => {
                let rewritten = 0;
                let remaining = 0;

                for (const file of Object.keys(assets).filter((name) => /\.m?js$/.test(name))) {
                    const code = assets[file].source().toString();
                    const matches = [...code.matchAll(FORWARDER)];
                    remaining += [...code.matchAll(ASSIGNMENT)].length - matches.length;
                    if (matches.length === 0) continue;

                    const source = new sources.ReplaceSource(assets[file]);
                    for (const match of matches) {
                        const [forwarder, args, target] = match;
                        const safe = `(...${args})=>{try{return(${target})(...${args})}finally{}}`;
                        source.replace(match.index, match.index + forwarder.length - 1, safe);
                    }
                    compilation.updateAsset(file, source);
                    rewritten += matches.length;
                }

                if (rewritten === 0 || remaining !== 0) {
                    compilation.errors.push(new WebpackError(
                        `${NAME}: ${rewritten} Skiko forwarders rewritten, ${remaining} left untouched. ` +
                        'Publishing this build may leave the site blank on Safari. Compare the loadedWasm._ calls ' +
                        'in the emitted JavaScript with webApp/webpack.config.d/safari-tail-call.js. If the fixed ' +
                        'Safari is already in use, delete that file and its note in DOCUMENTATION.md.'
                    ));
                }
            });
        });
    };

    config.plugins = config.plugins || [];
    config.plugins.push({ apply });
})();
