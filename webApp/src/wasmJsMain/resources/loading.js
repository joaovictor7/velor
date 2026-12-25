(function () {
    var portuguese = (navigator.language || "").toLowerCase().indexOf("pt") === 0;
    var loading = document.getElementById("loading");
    var gcModule = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]);
    var supported = typeof WebAssembly === "object" && WebAssembly.validate(gcModule);

    function message(text) {
        var paragraph = document.createElement("p");
        paragraph.textContent = text;
        loading.removeAttribute("aria-label");
        loading.replaceChildren(paragraph);
    }

    function fail() {
        if (!supported || !document.getElementById("loading")) return;
        message(portuguese ? "Não foi possível abrir o Velor" : "Velor could not be opened");
        var reload = document.createElement("button");
        reload.type = "button";
        reload.textContent = portuguese ? "Recarregar" : "Reload";
        reload.addEventListener("click", function () {
            window.location.reload();
        });
        loading.appendChild(reload);
    }

    document.documentElement.lang = portuguese ? "pt-BR" : "en";
    loading.setAttribute("aria-label", portuguese ? "Carregando" : "Loading");
    if (!supported) {
        message(portuguese
            ? "Este navegador não é compatível. " +
                "Atualize-o ou use uma versão recente do Chrome, Edge, Firefox ou Safari."
            : "This browser is not supported. " +
                "Update it or use a recent version of Chrome, Edge, Firefox or Safari.");
    }
    window.addEventListener("error", function (event) {
        var target = event.target;
        if (target === window || target.tagName === "SCRIPT") fail();
    }, true);
    window.addEventListener("unhandledrejection", fail);
})();
