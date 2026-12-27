// Workaround for the app blinking while the iPhone keyboard opens: Compose clears the canvas on every
// visualViewport resize, even when nothing changed size. Real size changes also reach it by ResizeObserver
// and matchMedia. It would also block the keyboard insets of enableBrowserWindowInsets, which is off.
// Delete this file, its script tag and its header in firebase.json once Compose only resizes a canvas that changed.
;(() => {
    const viewport = window.visualViewport;
    if (!viewport) return;

    let scale = viewport.scale;
    viewport.addEventListener('resize', (event) => {
        if (viewport.scale === scale) event.stopImmediatePropagation();
        scale = viewport.scale;
    }, true);
})();
