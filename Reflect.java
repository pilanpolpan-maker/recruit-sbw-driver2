package com.example.rsbwd;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * เรียกเมธอดของ Recruits / Superb Warfare / SBW NPC Squads ด้วยชื่อ (reflection)
 * เพื่อให้ build ได้โดยไม่ต้องมี jar ของมอดเหล่านั้นตอนคอมไพล์
 * ถ้าเรียกพลาดจะบันทึกลง latest.log ครั้งเดียวต่อเมธอด (ค้นคำว่า [rsbwd])
 */
final class Reflect {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Method> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Reflect() {}

    static Object call(Object target, String name, Object... args) {
        if (target == null) return null;
        String key = target.getClass().getName() + "#" + name + "/" + args.length;
        try {
            Method m = CACHE.get(key);
            if (m == null) {
                m = find(target.getClass(), name, args.length);
                if (m == null) {
                    log(key + " (method not found)", null);
                    return null;
                }
                CACHE.put(key, m);
            }
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            log(key, e.getCause() != null ? e.getCause() : e);
            return null;
        } catch (Throwable t) {
            log(key, t);
            return null;
        }
    }

    static void log(String what, Throwable t) {
        if (LOGGED.add(what)) {
            if (t != null) LOGGER.warn("[rsbwd] {} failed", what, t);
            else LOGGER.warn("[rsbwd] {}", what);
        }
    }

    private static Method find(Class<?> c, String name, int argCount) {
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == argCount
                    && !m.isBridge() && !m.isSynthetic()) {
                return m;
            }
        }
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == argCount
                        && !m.isBridge() && !m.isSynthetic()) {
                    try {
                        m.setAccessible(true);
                    } catch (Throwable t) {
                        return null;
                    }
                    return m;
                }
            }
        }
        return null;
    }

    static boolean isInstance(Object o, String className) {
        if (o == null) return false;
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(className)) return true;
        }
        return false;
    }

    /** พอร์ต Vehicles ของ SBW NPC Squads (ตัวที่มี driveToward / reverse / release) */
    static Object vehiclesPort() {
        try {
            ClassLoader cl = Reflect.class.getClassLoader();
            Class<?> ports = Class.forName("com.sbwnpc.squad.domain.port.Ports", true, cl);
            Object instance = ports.getField("INSTANCE").get(null);
            return call(instance, "getVehicles");
        } catch (Throwable t) {
            log("Ports.vehicles lookup", t);
            return null;
        }
    }
}
