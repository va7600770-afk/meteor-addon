package com.example.addon.modules;

import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.BoolSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.component.SwingAnimation;
import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class AppleFarmer extends Module {
private int timer = 0;
private float yawVelocity = 0f;
    private float pitchVelocity = 0f;
    private float STIFFNESS = 0.25f;
    private float DAMPING = 0.70f;
private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Задержка в тиках.")
        .defaultValue(10)
        .min(0)
        .sliderMax(100)
        .build()
    );
    
    private final Setting<Boolean> aim = sgGeneral.add(new BoolSetting.Builder()
    .name("aim")
    .description("Включает или выключает Aim.")
    .defaultValue(false)
    .build()
);
    private final Setting<Double> stiffness = sgGeneral.add(new DoubleSetting.Builder()
        .name("stiffness")
        .description("жесткость пружины")
        .defaultValue(0.25)
        .min(0.0)
        .sliderMax(1.0)
        .build()
        );
        
          private final Setting<Double> damp = sgGeneral.add(new DoubleSetting.Builder()
        .name("damping")
        .description("затухание энерции наводки")
        .defaultValue(0.70)
        .min(0.0)
        .sliderMax(0.99)
        .build()
    );
    public AppleFarmer() {
        super(AddonTemplate.CATEGORY, "AppleFarmer", "Фармит яблоки с деревьев.");
    }
    @Override
public void onDeactivate() {
    if (mc.options != null) {
        mc.options.keyAttack.setDown(false);
    }
    timer = 0;
}

private BlockPos findTargetBlock() {
    BlockPos playerPos = mc.player.blockPosition();
    BlockPos best = null;
    double bestDist = Double.MAX_VALUE;

    // Радиус поиска: 3 блока во все стороны, 2 вверх/вниз
    for (int x = -3; x <= 3; x++) {
        for (int y = -2; y <= 2; y++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos pos = playerPos.offset(x, y, z);
                BlockState state = mc.level.getBlockState(pos);

                // Проверка: подходит ли блок?
                if (state.is(BlockTags.LEAVES)) {
                    double dist = mc.player.distanceToSqr(Vec3.atCenterOf(pos));
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = pos;
                    }
                }
            }
        }
    }
    return best;   // null, если ничего не нашли
}
private void rotateTo(BlockPos pos) {
    double dx = pos.getX() + 0.5 - mc.player.getX();
    double dy = pos.getY() + 0.5 - (mc.player.getY() + mc.player.getEyeHeight());
    double dz = pos.getZ() + 0.5 - mc.player.getZ();

    float targetYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
    float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));

    float currentYaw = mc.player.getYRot();
    float currentPitch = mc.player.getXRot();

    // 1. Вычисляем кратчайшую разницу углов (учитывая переход через 180/-180 градусов)
    float yawDiff = wrapDegrees(targetYaw - currentYaw);
    float pitchDiff = targetPitch - currentPitch;

    // 2. Пружинная физика (Spring)
    // Сила тянет к цели, затухание тормозит инерцию
    yawVelocity = (yawVelocity + yawDiff * STIFFNESS) * DAMPING;
    pitchVelocity = (pitchVelocity + pitchDiff * STIFFNESS) * DAMPING;

    float nextYaw = currentYaw + yawVelocity;
    float nextPitch = currentPitch + pitchVelocity;

    // 3. Коррекция GCD (шаг сетки чувствительности мыши в Minecraft)
    float gcd = getGCD();
    
    float deltaYaw = nextYaw - currentYaw;
    float deltaPitch = nextPitch - currentPitch;

// Округляем до ближайшего кратного GCD
deltaYaw = Math.round(deltaYaw / gcd) * gcd;
deltaPitch = Math.round(deltaPitch / gcd) * gcd;

    float finalYaw = currentYaw + deltaYaw;
    // Ограничиваем Pitch стандартными пределами игры [-90, 90]
    float finalPitch = Math.max(-90f, Math.min(90f, currentPitch + deltaPitch));

    mc.player.setYRot(finalYaw);
    mc.player.setXRot(finalPitch);
}

// Вычисление минимального шага поворота на основе настроек чувствительности
private float getGCD() {
    double sensitivity = mc.options.sensitivity().get();
    double f = sensitivity * 0.6 + 0.2;
    double gcd = f * f * f * 1.2; // В некоторых версиях 8.0 * 0.15, что равно 1.2
    return (float) gcd;
}
// Нормализация угла в диапазон [-180, 180]
private float wrapDegrees(float value) {
    value = value % 360.0f;
    if (value >= 180.0f) value -= 360.0f;
    if (value < -180.0f) value += 360.0f;
    return value;
}

@EventHandler
private void onTick(TickEvent.Pre event) {
    if (mc.player == null || mc.level == null || mc.gameMode == null) return;
STIFFNESS = stiffness.get().floatValue();
    DAMPING = damp.get().floatValue();
    BlockHitResult blockHit;

    if (aim.get()) {
        BlockPos targetPos = findTargetBlock();
        if (targetPos == null) {
            mc.options.keyAttack.setDown(false);
            return;
        }
        rotateTo(targetPos);   // ← просто вызов, без { }
        blockHit = new BlockHitResult(
            Vec3.atCenterOf(targetPos),
            Direction.UP,
            targetPos,
            false
        );
    } else {
        // ← переименовали pattern variable в hit
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            mc.options.keyAttack.setDown(false);
            return;
        }
        blockHit = hit;
    }

    BlockState state = mc.level.getBlockState(blockHit.getBlockPos());

    // 2. Саженец → костная мука
    if (state.is(BlockTags.SAPLINGS)) {
        mc.options.keyAttack.setDown(false);
        FindItemResult boneMeal = InvUtils.findInHotbar(Items.BONE_MEAL);
        if (boneMeal.found()) {
            if (mc.player.getInventory().getSelectedSlot() != boneMeal.slot()) {
                InvUtils.swap(boneMeal.slot(), false);
            }
    timer++;
    if (timer < delay.get()) return;
    
    timer = 0;
            if (mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHit).consumesAction()) {
                mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
               
            }
        }
        return;
    }
    // 3. Бревно → топор + ЛКМ
    else if (state.is(BlockTags.LOGS)) {
        FindItemResult axe = InvUtils.findInHotbar(itemStack -> itemStack.is(ItemTags.AXES));
        if (axe.found()) {
            if (mc.player.getInventory().getSelectedSlot() != axe.slot()) {
                InvUtils.swap(axe.slot(), false);
            }
            mc.options.keyAttack.setDown(true);
        } else {
            mc.options.keyAttack.setDown(false);
        }
    }
    // 4. Листва → ЛКМ без топора
    else if (state.is(BlockTags.LEAVES)) {
        mc.options.keyAttack.setDown(true);
    }
    // 5. Любой другой блок → отпускаем ЛКМ
    else {
        mc.options.keyAttack.setDown(false);
    }
}
}