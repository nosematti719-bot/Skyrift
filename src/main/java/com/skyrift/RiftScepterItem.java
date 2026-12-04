package com.skyrift;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class RiftScepterItem extends Item {
    public RiftScepterItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(200));
        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();

        double riftY = Math.min(target.y + 220, level.getMaxBuildHeight() - 2);
        SkyRiftEntity rift = new SkyRiftEntity(SkyRiftMod.SKY_RIFT.get(), level);
        rift.setPos(target.x, riftY, target.z);
        level.addFreshEntity(rift);

        player.getCooldowns().addCooldown(this, 20 * 30);
        return InteractionResultHolder.consume(stack);
    }
}
