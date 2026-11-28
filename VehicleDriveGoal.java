package com.example.rsbwd;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * เมื่อ recruit เป็นคนขับ/นักบิน (ผู้โดยสารคนแรก) ของยานพาหนะ Superb Warfare
 * ให้ขับ/บินไปยังจุดที่ Recruits สั่งไว้ (move / hold / follow) โดยใช้ความสามารถของ SBW NPC Squads
 *  - รถล้อ รถราง เรือ : Vehicles.driveToward / reverse / release
 *  - เฮลิคอปเตอร์     : HelicopterPilot (ใช้ตัวควบคุมการบินของ NPC Squads)
 * ไม่ยุ่งกับการยิงและไม่แตะคำสั่งอื่นของ Recruits
 */
public class VehicleDriveGoal extends Goal {

    private static final String VEHICLE_CLASS = "com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity";

    // ปรับได้
    private static final double ARRIVE_RADIUS = 5.0;   // ถึงจุดที่สั่งแล้วหยุดในรัศมีนี้ (บล็อก) - รถ/เรือ
    private static final double FOLLOW_RADIUS = 12.0;  // ตอนตามเจ้าของให้หยุดห่างเท่านี้ - รถ/เรือ
    private static final int STUCK_TICKS = 100;        // ติดนานเท่านี้ (tick) แล้วถอย - รถ/เรือ
    private static final int REVERSE_TICKS = 50;       // ถอยนานเท่านี้ (tick)

    private final PathfinderMob mob;
    private final HelicopterPilot pilot = new HelicopterPilot();
    private Entity driving;
    private boolean followMode;
    private int stuckTicks;
    private int reverseTicks;
    private boolean turnLeft;
    private float lastYaw;

    public VehicleDriveGoal(PathfinderMob mob) {
        this.mob = mob;
        // ไม่ล็อกแฟล็กใด ๆ จะได้ไม่ขัดกับ goal ยิง/ต่อสู้ของ Recruits
        this.setFlags(EnumSet.noneOf(Goal.Flag.class));
    }

    @Override
    public boolean canUse() {
        return driverVehicle() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return driverVehicle() != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        stuckTicks = 0;
        reverseTicks = 0;
    }

    @Override
    public void stop() {
        if (driving != null) {
            if ("HELICOPTER".equals(engineName(driving))) {
                pilot.release(driving);
            } else {
                Object vehicles = Reflect.vehiclesPort();
                if (vehicles != null) Reflect.call(vehicles, "release", driving);
            }
            driving = null;
        }
    }

    @Override
    public void tick() {
        Entity v = driverVehicle();
        if (v == null) return;
        driving = v;

        String engine = engineName(v);

        if (engine.equals("HELICOPTER")) {
            if (mob.level() instanceof ServerLevel level) {
                pilot.tick(level, v, destination());
            }
            return;
        }
        if (!(engine.equals("WHEEL") || engine.equals("TRACK") || engine.equals("SHIP"))) return;

        Object vehicles = Reflect.vehiclesPort();
        if (vehicles == null) return;
        if (Boolean.FALSE.equals(Reflect.call(vehicles, "isOperational", v))) {
            Reflect.call(vehicles, "release", v);
            return;
        }

        Vec3 dest = destination();
        if (dest == null) {
            Reflect.call(vehicles, "release", v);
            stuckTicks = 0;
            return;
        }

        double dx = dest.x - v.getX();
        double dz = dest.z - v.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double arrive = followMode ? FOLLOW_RADIUS : ARRIVE_RADIUS;
        if (dist < arrive) {
            Reflect.call(vehicles, "release", v);
            stuckTicks = 0;
            reverseTicks = 0;
            return;
        }

        // ถอยออกจากจุดที่ติด
        if (reverseTicks > 0) {
            reverseTicks--;
            Reflect.call(vehicles, "reverse", v, turnLeft);
            lastYaw = v.getYRot();
            return;
        }

        // ตรวจว่าติด: ไม่เคลื่อนที่และไม่หมุนด้วย
        double speed = v.getDeltaMovement().horizontalDistance();
        double yawDelta = Math.abs(Mth.wrapDegrees(v.getYRot() - lastYaw));
        lastYaw = v.getYRot();
        if (speed < 0.03 && yawDelta < 0.3) {
            stuckTicks++;
        } else {
            stuckTicks = 0;
        }
        if (stuckTicks > STUCK_TICKS) {
            stuckTicks = 0;
            reverseTicks = REVERSE_TICKS;
            turnLeft = !turnLeft;
            return;
        }

        // พารามิเตอร์ตัวที่สามของ driveToward คือ "อนุญาตให้เดินหน้า" ต้องเป็น true เสมอ
        Reflect.call(vehicles, "driveToward", v, dest, true);
    }

    /** ยานพาหนะ SBW ที่ recruit นั่งอยู่ในฐานะคนขับ (ผู้โดยสารคนแรก) */
    private Entity driverVehicle() {
        Entity v = mob.getVehicle();
        if (v == null || !Reflect.isInstance(v, VEHICLE_CLASS)) return null;
        if (v.getFirstPassenger() != mob) return null;
        return v;
    }

    private static String engineName(Entity vehicle) {
        Object data = Reflect.call(vehicle, "computed");
        Object type = Reflect.call(data, "getEngineType");
        return type instanceof Enum<?> e ? e.name() : String.valueOf(type);
    }

    /** จุดหมายจากคำสั่งของ Recruits: move > hold > follow */
    private Vec3 destination() {
        if (Boolean.TRUE.equals(Reflect.call(mob, "getShouldMovePos"))) {
            Object p = Reflect.call(mob, "getMovePos");
            if (p instanceof BlockPos bp) {
                followMode = false;
                return Vec3.atCenterOf(bp);
            }
        }
        if (Boolean.TRUE.equals(Reflect.call(mob, "getShouldHoldPos"))) {
            Object p = Reflect.call(mob, "getHoldPos");
            if (p instanceof Vec3 hold) {
                followMode = false;
                return hold;
            }
        }
        if (Boolean.TRUE.equals(Reflect.call(mob, "getShouldFollow"))) {
            Object o = Reflect.call(mob, "getOwner");
            if (o instanceof Player owner) {
                followMode = true;
                return owner.position();
            }
        }
        return null;
    }
}
