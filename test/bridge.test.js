const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { test } = require('node:test');
const { runInNewContext } = require('node:vm');

const bridgePath = require.resolve('../www/CordovaAndroidMediaStore');
const bridgeSource = readFileSync(bridgePath, 'utf8');

function loadBridge(exec) {
    const exports = {};
    runInNewContext(bridgeSource, {
        exports,
        require(moduleName) {
            assert.equal(moduleName, 'cordova/exec');
            return exec;
        }
    }, { filename: bridgePath });
    return exports;
}

test('store forwards the existing arguments and callbacks to Android', (t) => {
    const exec = t.mock.fn();
    const { store } = loadBridge(exec);
    const success = t.mock.fn();
    const error = t.mock.fn();

    store('aW1hZ2U=', 'Pictures/Album', 'capture.png', success, error);

    assert.equal(exec.mock.callCount(), 1);
    const [onSuccess, onError, service, action, args] = exec.mock.calls[0].arguments;
    assert.equal(onSuccess, success);
    assert.equal(onError, error);
    assert.equal(service, 'CordovaAndroidMediaStore');
    assert.equal(action, 'store');
    assert.deepEqual(Array.from(args), ['aW1hZ2U=', 'Pictures/Album', 'capture.png']);
});

test('store forwards a JPEG filename without requiring any new arguments', (t) => {
    const exec = t.mock.fn();
    const { store } = loadBridge(exec);

    store('aW1hZ2U=', 'Pictures', 'capture.JPEG');

    assert.equal(exec.mock.callCount(), 1);
    const [success, error, , , args] = exec.mock.calls[0].arguments;
    assert.equal(success, undefined);
    assert.equal(error, undefined);
    assert.deepEqual(Array.from(args), ['aW1hZ2U=', 'Pictures', 'capture.JPEG']);
});
