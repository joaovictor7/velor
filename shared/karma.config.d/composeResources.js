const resources = config.basePath + "/kotlin/composeResources/**";
config.files.push({ pattern: resources, included: false, served: true, watched: false });
config.proxies = Object.assign(config.proxies || {}, { "/composeResources/": "/base/kotlin/composeResources/" });
config.client.mocha = Object.assign(config.client.mocha || {}, { timeout: 30000 });
