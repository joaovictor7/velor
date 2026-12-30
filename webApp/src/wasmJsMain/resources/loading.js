(function () {
    var portuguese = (navigator.language || "").toLowerCase().indexOf("pt") === 0;
    var app = document.getElementById("app");
    var loading = document.getElementById("loading");
    var gcModule = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]);
    var hasWasmGc = typeof WebAssembly === "object" && WebAssembly.validate(gcModule);
    var hasWebGl2 = !!document.createElement("canvas").getContext("webgl2");
    // Longer than the slowest session restore, which keeps the loading on screen.
    var firstScreenTimeoutMs = 75000;

    function message(text) {
        var paragraph = document.createElement("p");
        paragraph.textContent = text;
        loading.removeAttribute("aria-label");
        loading.replaceChildren(paragraph);
    }

    function offerReload() {
        if (!hasWasmGc || !hasWebGl2 || !loading.isConnected) return;
        message(portuguese ? "Não foi possível abrir o Velor" : "Velor could not be opened");
        var reload = document.createElement("button");
        reload.type = "button";
        reload.textContent = portuguese ? "Recarregar" : "Reload";
        reload.addEventListener("click", function () {
            window.location.reload();
        });
        loading.appendChild(reload);
    }

    // Once Compose is mounted the app handles its own errors, and only the timeout offers to reload.
    function fail() {
        if (app.childElementCount === 0) offerReload();
    }

    document.documentElement.lang = portuguese ? "pt-BR" : "en";
    loading.setAttribute("aria-label", portuguese ? "Carregando" : "Loading");
    if (!hasWasmGc) {
        message(portuguese
            ? "Este navegador não é compatível. " +
                "Atualize-o ou use uma versão recente do Chrome, Edge, Firefox ou Safari."
            : "This browser is not supported. " +
                "Update it or use a recent version of Chrome, Edge, Firefox or Safari.");
    } else if (!hasWebGl2) {
        message(portuguese
            ? "O Velor precisa do WebGL2. Ative a aceleração de hardware do navegador ou atualize-o."
            : "Velor needs WebGL2. Turn on hardware acceleration in your browser or update it.");
    } else {
        fetch("/health").catch(function () {});
    }
    new MutationObserver(function (changes, observer) {
        observer.disconnect();
        setTimeout(offerReload, firstScreenTimeoutMs);
    }).observe(app, { childList: true });
    window.addEventListener("error", function (event) {
        var target = event.target;
        if (target === window || target.tagName === "SCRIPT") fail();
    }, true);
    window.addEventListener("unhandledrejection", fail);
})();
