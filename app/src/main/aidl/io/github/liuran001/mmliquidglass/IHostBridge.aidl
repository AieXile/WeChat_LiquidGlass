package io.github.liuran001.mmliquidglass;

import android.os.Bundle;

// Same authenticated operations as the diagnostics provider. The endpoint selects the host.
interface IHostBridge {
    Bundle call(String method, String arg, in Bundle data);
}
