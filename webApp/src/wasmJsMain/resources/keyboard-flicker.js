(() => {
    const requestFrame = window.requestAnimationFrame.bind(window);
    const cancelFrame = window.cancelAnimationFrame.bind(window);
    const pendingFrames = new Map();
    let lastTimestamp = 0;

    function runFrame(callback, timestamp) {
        lastTimestamp = Math.max(lastTimestamp, timestamp);
        callback(lastTimestamp);
    }

    function drawBeforePaint() {
        for (const [id, callback] of [...pendingFrames]) {
            if (!pendingFrames.delete(id)) continue;
            cancelFrame(id);
            try {
                runFrame(callback, performance.now());
            } catch (error) {
                window.reportError(error);
            }
        }
    }

    window.requestAnimationFrame = (callback) => {
        const id = requestFrame((timestamp) => {
            pendingFrames.delete(id);
            runFrame(callback, timestamp);
        });
        pendingFrames.set(id, callback);
        return id;
    };

    window.cancelAnimationFrame = (id) => {
        pendingFrames.delete(id);
        cancelFrame(id);
    };

    window.ResizeObserver = class extends window.ResizeObserver {
        constructor(callback) {
            super((entries, observer) => {
                callback.call(observer, entries, observer);
                if (entries.some((entry) => entry.target.id === 'app')) drawBeforePaint();
            });
        }
    };

    const viewport = window.visualViewport;
    if (!viewport) return;

    let scale = viewport.scale;
    viewport.addEventListener('resize', (event) => {
        if (viewport.scale === scale) event.stopImmediatePropagation();
        scale = viewport.scale;
    }, true);

    const addViewportListener = viewport.addEventListener.bind(viewport);
    viewport.addEventListener = (type, listener, options) => {
        if (type !== 'resize' || typeof listener !== 'function') {
            addViewportListener(type, listener, options);
            return;
        }
        addViewportListener(type, (event) => {
            listener.call(viewport, event);
            drawBeforePaint();
        }, options);
    };
})();
