if (config.mode === 'production' && !process.argv.includes('serve')) {
    const bundleName = config.output.filename;
    config.output.filename = (chunkData) => bundleName(chunkData).replace(/\.js$/, '.[contenthash].js');
}
