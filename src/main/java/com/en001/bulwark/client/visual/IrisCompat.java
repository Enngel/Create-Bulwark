package com.en001.bulwark.client.visual;

import com.en001.bulwark.Bulwark;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

public final class IrisCompat {
    private static final String API_CLASS = "net.irisshaders.iris.api.v0.IrisApi";
    private static final Method GET_INSTANCE = method("getInstance", true);
    private static final Method IS_SHADOW_PASS = method("isRenderingShadowPass", false);
    private static final Method IN_USE = method("isShaderPackInUse", false);
    private static final AtomicBoolean FAILURE_LOGGED = new AtomicBoolean();

    private IrisCompat() {
    }

    static boolean shadersInUse() {
        if (GET_INSTANCE == null || IN_USE == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(IN_USE.invoke(GET_INSTANCE.invoke(null)));
        } catch (IllegalAccessException | InvocationTargetException e) {
            return false;
        }
    }

    static boolean renderingShadowPass() {
        if (GET_INSTANCE == null || IS_SHADOW_PASS == null) {
            return false;
        }
        try {
            Object api = GET_INSTANCE.invoke(null);
            return Boolean.TRUE.equals(IS_SHADOW_PASS.invoke(api));
        } catch (IllegalAccessException | InvocationTargetException e) {
            if (FAILURE_LOGGED.compareAndSet(false, true)) {
                Bulwark.LOG.warn("[Bulwark] Could not query Iris shadow-pass state; continuing with the normal renderer", e);
            }
            return false;
        }
    }

    public static boolean switchShaders(String pack) {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            if (pack != null) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack);
            }
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, pack != null);
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            Bulwark.LOG.warn("[Bulwark] Could not switch shaders to {}: {}", pack, e.toString());
            return false;
        }
    }

    private static Method method(String name, boolean isStatic) {
        try {
            Class<?> api = Class.forName(API_CLASS);
            Method method = api.getMethod(name);
            if (isStatic != java.lang.reflect.Modifier.isStatic(method.getModifiers())) {
                Bulwark.LOG.warn("[Bulwark] Iris API method {} has an unexpected static modifier", name);
                return null;
            }
            return method;
        } catch (ClassNotFoundException e) {
            return null;
        } catch (NoSuchMethodException | LinkageError e) {
            Bulwark.LOG.warn("[Bulwark] Iris shadow-pass integration is unavailable", e);
            return null;
        }
    }
}
