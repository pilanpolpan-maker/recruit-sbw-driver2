Recruits SBW Driver (NeoForge 1.21.1) - แอดออนฝั่งเซิร์ฟเวอร์/เดี่ยว

ทำอะไร: เมื่อ recruit นั่งเป็นคนขับ/นักบิน (ผู้โดยสารคนแรก) ของยานพาหนะ Superb Warfare
        - WHEEL / TRACK / SHIP: ขับไปยังจุดที่ Recruits สั่งไว้ (move > hold > follow) ถึงแล้วหยุด ติดแล้วถอย
        - HELICOPTER: ขึ้นบิน -> บินไปจุดหมาย -> ลอยนิ่งเหนือจุดหมาย (ไม่ลงจอด ไม่กระโดดออก)
ใช้ความสามารถขับของ [SBW] NPC Squads (เรียก Ports.vehicles.driveToward / reverse / release ด้วย reflection)
ไม่ยุ่งกับการยิง ไม่แตะคำสั่ง/ฟีเจอร์อื่นของ NPC Squads ไม่รวมเครื่องบินปีกตรึง

ต้องมีในโฟลเดอร์ mods: Recruits 1.15.2, Superb Warfare 0.8.9.1+, [SBW] NPC Squads 0.6.0+, SmartBrainLib, Kotlin for Forge

ไฟล์:
  build.gradle, settings.gradle, gradle.properties
  .github/workflows/build.yml
  src/main/resources/META-INF/neoforge.mods.toml, src/main/resources/pack.mcmeta
  src/main/java/com/example/rsbwd/RecruitsSbwDriver.java   (เพิ่ม goal ให้ recruit ทุกตัว)
  src/main/java/com/example/rsbwd/VehicleDriveGoal.java    (ตรรกะขับ ปรับค่าด้านบนไฟล์ได้)
  src/main/java/com/example/rsbwd/HelicopterPilot.java     (ตรรกะบินเฮลิคอปเตอร์)
  src/main/java/com/example/rsbwd/Reflect.java             (ตัวช่วยเรียกเมธอดด้วยชื่อ)

Build: push ขึ้น GitHub แล้วดูแท็บ Actions -> Artifacts   ยังไม่ได้ compile/ทดสอบในเกม

ถ้าไม่ทำงาน: ค้น [rsbwd] ใน logs/latest.log จะมีบรรทัดบอกว่าเรียกเมธอดไหนพลาด
