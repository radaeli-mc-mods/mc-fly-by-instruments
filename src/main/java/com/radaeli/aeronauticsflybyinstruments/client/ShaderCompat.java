package com.radaeli.aeronauticsflybyinstruments.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.fml.ModList;

/**
 * What the Iris shader loader is doing, read through its public API by reflection, so the mod needs no Iris jar to
 * build and runs the same without it. Every failure reads as "no shader pack".
 */
final class ShaderCompat {
    private ShaderCompat() {}

    /** Whether Iris is loaded at all. */
    static boolean irisLoaded() {
        return Api.INSTANCE != null;
    }

    /** Whether the Iris buffer wrapper can be taken off ({@link #unwrap}). */
    static boolean canUnwrap() {
        return Api.WRAPPER != null && Api.ORIGINAL != null;
    }

    /** Whether a shader pack is in use: world geometry then goes through the pack's programs. */
    static boolean packInUse() {
        return call(Api.PACK_IN_USE);
    }

    /** Whether the current pass draws the pack's shadow map. */
    static boolean shadowPass() {
        return call(Api.SHADOW_PASS);
    }

    /**
     * The buffer source a block entity renderer was given, without the wrapper Iris puts around it. Iris wraps
     * every render type asked for during block entity rendering so that it draws in its {@code BLOCK_ENTITIES}
     * phase, and in that phase even the emissive entity shader goes to the pack's lit {@code gbuffers_block}.
     * Asked from the original source, the type keeps its own program ({@code gbuffers_spidereyes}).
     */
    static MultiBufferSource unwrap(MultiBufferSource buffers) {
        if (Api.WRAPPER == null || Api.ORIGINAL == null) return buffers;
        // Unwrap nested wrappers too, with a bound in case a source ever wraps itself.
        for (int depth = 0; depth < 4 && Api.WRAPPER.isInstance(buffers); depth++) {
            try {
                buffers = (MultiBufferSource) Api.ORIGINAL.invoke(buffers);
            } catch (Throwable ignored) {
                return buffers;
            }
        }
        return buffers;
    }

    private static boolean call(MethodHandle method) {
        if (Api.INSTANCE == null || method == null) return false;
        try {
            return (boolean) method.invoke(Api.INSTANCE);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Resolved once, on first use. */
    private static final class Api {
        static final Object INSTANCE;
        static final MethodHandle PACK_IN_USE, SHADOW_PASS;
        /** Iris internals (not its API), optional: without them the wrapper is simply kept. */
        static final Class<?> WRAPPER;
        static final MethodHandle ORIGINAL;

        static {
            Object instance = null;
            MethodHandle packInUse = null, shadowPass = null;
            boolean iris = false;
            try {
                iris = ModList.get() != null && ModList.get().isLoaded("iris");
                if (iris) {
                    Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    var lookup = MethodHandles.publicLookup();
                    instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
                    packInUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class));
                    shadowPass = lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class));
                }
            } catch (Throwable ignored) {
                instance = null;
            }
            INSTANCE = instance;
            PACK_IN_USE = packInUse;
            SHADOW_PASS = shadowPass;

            Class<?> wrapper = null;
            MethodHandle original = null;
            try {
                if (iris) {
                    wrapper = Class.forName("net.irisshaders.iris.layer.BufferSourceWrapper");
                    original = MethodHandles.publicLookup().findVirtual(wrapper, "getOriginal",
                            MethodType.methodType(MultiBufferSource.class));
                }
            } catch (Throwable ignored) {
                wrapper = null;
                original = null;
            }
            WRAPPER = wrapper;
            ORIGINAL = original;
        }
    }
}
