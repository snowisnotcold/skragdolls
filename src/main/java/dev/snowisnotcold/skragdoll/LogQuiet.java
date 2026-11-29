package dev.snowisnotcold.skragdoll;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Silences jME3's own chatty logger (it logs at INFO by default), and authlib's
 * YggdrasilMinecraftSessionService (SLF4J/Log4j, not java.util.logging) - it logs a full
 * stack trace at ERROR on every Mojang 429, which our own retry in SkinCache already
 * handles and logs concisely.
 */
final class LogQuiet {

    private LogQuiet() {
    }

    static void apply() {
        Logger.getLogger("com.jme3").setLevel(Level.WARNING);
        try {
            org.apache.logging.log4j.core.config.Configurator.setLevel(
                "com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService",
                org.apache.logging.log4j.Level.OFF);
        } catch (Throwable ignored) {
            // Log4j not on the classpath for some reason - not worth failing startup over.
        }
    }
}
