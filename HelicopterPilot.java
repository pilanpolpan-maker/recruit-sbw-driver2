package com.example.rsbwd;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * ให้ recruit ที่เป็นนักบินบินเฮลิคอปเตอร์ SBW ไปยังจุดหมาย โดยใช้ตัวควบคุมการบินของ
 * [SBW] NPC Squads (HelicopterPilotBehaviour: fly / climbStraight / rollRate / cutControls)
 * ลำดับเดียวกับของ NPC: TAKEOFF -> TRANSIT -> STATION (ลอยนิ่งเหนือจุดหมาย)
 * ไม่มีการลงจอด ไม่มีการกระโดดออกจากเครื่อง
 */
final class HelicopterPilot {

    private enum Phase { TAKEOFF, TRANSIT, STATION }

    // ค่าเดียวกับของ NPC Squads (HelicopterPilotBehaviour)
    private static final double MIN_TRANSLATE_HEIGHT = 6.0;  // สูงจากพื้นเท่านี้แล้วเริ่มบินไปข้างหน้า
    private static final double CRUISE_CLEARANCE = 28.0;     // ระยะสูงจากภูมิประเทศตอนเดินทาง
    private static final double CRUISE_SPEED = 0.85;
    private static final double HOLD_SPEED = 0.15;
    private static final double ON_STATION_RADIUS = 8.0;     // ถึงจุดหมายเมื่อห่างไม่เกินนี้
    private static final double OFF_STATION_RADIUS = 20.0;   // หลุดจากจุดหมายเกินนี้แล้วบินกลับ
    // ค่าที่ผมกำหนดเอง
    private static final double TAKEOFF_CLIMB = 12.0;        // ไต่ขึ้นไปสูงจากพื้นเท่านี้ก่อนออกตัว

    private Object behaviour;   // HelicopterPilotBehaviour (ใช้เป็นกล่องเครื่องมือ)
    private Object helicopters; // Helicopters.INSTANCE
    private boolean initDone;
    private Phase phase = Phase.TAKEOFF;

    private boolean init() {
        if (initDone) return behaviour != null && helicopters != null;
        initDone = true;
        try {
            ClassLoader cl = HelicopterPilot.class.getClassLoader();
            Class<?> b = Class.forName("com.sbwnpc.squad.entity.ai.HelicopterPilotBehaviour", true, cl);
            behaviour = b.getDeclaredConstructor().newInstance();
            Class<?> h = Class.forName("com.sbwnpc.squad.vehicle.Helicopters", true, cl);
            helicopters = h.getField("INSTANCE").get(null);
        } catch (Throwable t) {
            Reflect.log("helicopter init", t);
            behaviour = null;
            helicopters = null;
        }
        return behaviour != null && helicopters != null;
    }

    void release(Entity v) {
        if (init()) Reflect.call(behaviour, "cutControls", v);
        phase = Phase.TAKEOFF;
    }

    /** dest = null แปลว่าไม่มีจุดหมาย (ลอยนิ่งถ้าอยู่กลางอากาศ ไม่ก็ปล่อยคันบังคับ) */
    void tick(ServerLevel level, Entity v, Vec3 dest) {
        if (!init()) return;

        if (Boolean.FALSE.equals(Reflect.call(helicopters, "canFly", v))) {
            Reflect.call(behaviour, "cutControls", v);
            return;
        }

        float rollRate = asFloat(Reflect.call(behaviour, "rollRate", v));
        int groundY = asInt(Reflect.call(behaviour, "groundY", level, v.getX(), v.getZ()), (int) v.getY());
        double height = v.getY() - groundY;
        boolean airborne = height > 2.0;
        Vec3 here = v.position();
        Vec3 ahead = here.add(v.getLookAngle().scale(10.0)); // หันหน้าไปทางเดิมตอนลอยนิ่ง

        if (dest == null) {
            phase = Phase.TAKEOFF;
            if (!airborne) {
                Reflect.call(behaviour, "cutControls", v);
            } else {
                Reflect.call(behaviour, "fly", level, v, here, ahead, HOLD_SPEED, rollRate, CRUISE_CLEARANCE);
            }
            return;
        }

        double dx = dest.x - v.getX();
        double dz = dest.z - v.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);

        if (!airborne) phase = Phase.TAKEOFF;

        if (phase == Phase.TAKEOFF) {
            if (height > MIN_TRANSLATE_HEIGHT) {
                phase = Phase.TRANSIT;
            } else {
                Reflect.call(behaviour, "climbStraight", v, groundY + TAKEOFF_CLIMB, rollRate);
                return;
            }
        }

        if (phase == Phase.TRANSIT) {
            if (dist < ON_STATION_RADIUS) {
                phase = Phase.STATION;
            } else {
                Reflect.call(behaviour, "fly", level, v, dest, dest, CRUISE_SPEED, rollRate, CRUISE_CLEARANCE);
                return;
            }
        }

        // STATION: ลอยนิ่งเหนือจุดหมาย หลุดออกเกินรัศมีค่อยบินกลับ
        if (dist > OFF_STATION_RADIUS) {
            phase = Phase.TRANSIT;
            Reflect.call(behaviour, "fly", level, v, dest, dest, CRUISE_SPEED, rollRate, CRUISE_CLEARANCE);
        } else {
            Reflect.call(behaviour, "fly", level, v, dest, ahead, HOLD_SPEED, rollRate, CRUISE_CLEARANCE);
        }
    }

    private static float asFloat(Object o) {
        return o instanceof Number n ? n.floatValue() : 0.0F;
    }

    private static int asInt(Object o, int fallback) {
        return o instanceof Number n ? n.intValue() : fallback;
    }
}
