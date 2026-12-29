package io.github.liuran001.mmliquidglass;

import androidx.compose.ui.graphics.Shape;
import com.kyant.backdrop.BackdropEffectScopeImpl;
import com.kyant.backdrop.RuntimeShader;
import com.kyant.backdrop.RuntimeShaderKt;

// The catalog gets this scope from Modifier.drawBackdrop. WeChat supplies
// a native recording canvas instead. Keep the JVM adapter pinned to Backdrop 2.0.2.
final class KyantScope extends BackdropEffectScopeImpl {
    private Shape shape;

    KyantScope(Shape shape) {
        this.shape = shape;
    }

    @Override public Shape getShape() { return shape; }

    void updateShape(Shape shape) { this.shape = shape; }

    static android.graphics.Shader nativeShader(RuntimeShader shader) {
        return RuntimeShaderKt.asComposeShader(shader);
    }
}
