package com.akmmod.item;

import com.akmmod.registry.ModItems;
import com.akmmod.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * AKM assault rifle.
 * - Hold right mouse button: full-auto fire, 600 rounds per minute.
 * - R: reload (needs 7.62x39mm cartridges in the inventory, takes 2 seconds).
 * - 30 round magazine, the ammo bar on the item shows what is left.
 * - Hitscan bullets, headshots do double damage.
 */
public class AkmItem extends Item {
    public static final int MAGAZINE_SIZE = 30;
    public static final int RELOAD_TICKS = 40;

    /** Damage of one bullet (8 = 4 hearts). */
    private static final float DAMAGE = 8.0F;
    private static final float HEADSHOT_MULTIPLIER = 2.0F;
    private static final double RANGE = 120.0D;
    /** One shot every 2 ticks = 600 rpm. */
    private static final int TICKS_BETWEEN_SHOTS = 2;

    private static final String TAG_AMMO = "Ammo";
    private static final String TAG_RELOAD = "Reload";
    private static final String TAG_LAST_SHOT = "LastShot";

    public AkmItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------
    // NBT state
    // ------------------------------------------------------------------

    /** A rifle that has never been touched comes with a full magazine. */
    public static int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_AMMO)) {
            return MAGAZINE_SIZE;
        }
        return tag.getInt(TAG_AMMO);
    }

    private static void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt(TAG_AMMO, Mth.clamp(ammo, 0, MAGAZINE_SIZE));
    }

    public static int getReloadTicks(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_RELOAD);
    }

    public static boolean isReloading(ItemStack stack) {
        return getReloadTicks(stack) > 0;
    }

    private static void setReloadTicks(ItemStack stack, int ticks) {
        stack.getOrCreateTag().putInt(TAG_RELOAD, ticks);
    }

    // ------------------------------------------------------------------
    // Using the rifle
    // ------------------------------------------------------------------

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isReloading(stack)) {
            return InteractionResultHolder.fail(stack);
        }
        if (getAmmo(stack) <= 0) {
            if (!level.isClientSide) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.AKM_EMPTY.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof Player player)) {
            return;
        }
        int elapsed = getUseDuration(stack) - remainingUseDuration;
        if (elapsed % TICKS_BETWEEN_SHOTS != 0) {
            return;
        }

        if (level.isClientSide) {
            // Recoil is applied on the client of the shooter only (the client owns the camera).
            if (player.isLocalPlayer() && getAmmo(stack) > 0 && !isReloading(stack)) {
                com.akmmod.client.AkmClientState.onShot(player);
            }
            return;
        }

        if (isReloading(stack)) {
            player.stopUsingItem();
            return;
        }
        if (getAmmo(stack) <= 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.AKM_EMPTY.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            player.stopUsingItem();
            return;
        }

        // Protection against re-click tricks: never faster than the cyclic rate.
        long now = level.getGameTime();
        CompoundTag tag = stack.getOrCreateTag();
        if (now - tag.getLong(TAG_LAST_SHOT) < TICKS_BETWEEN_SHOTS) {
            return;
        }
        tag.putLong(TAG_LAST_SHOT, now);

        setAmmo(stack, getAmmo(stack) - 1);
        fireBullet((ServerLevel) level, player);
    }

    // ------------------------------------------------------------------
    // The bullet
    // ------------------------------------------------------------------

    private void fireBullet(ServerLevel level, Player player) {
        RandomSource random = level.random;

        // Spread: tight when standing still or sneaking, wider when moving.
        double spread = 0.010D;
        if (player.isShiftKeyDown()) {
            spread *= 0.5D;
        }
        if (player.getDeltaMovement().horizontalDistanceSqr() > 0.004D) {
            spread *= 2.0D;
        }
        if (!player.onGround()) {
            spread *= 3.0D;
        }

        if (com.akmmod.network.AimTracker.isAiming(player)) {
            spread *= 0.35D;
        }

        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(
                look.x + random.nextGaussian() * spread,
                look.y + random.nextGaussian() * spread,
                look.z + random.nextGaussian() * spread).normalize();
        Vec3 end = start.add(dir.scale(RANGE));

        BlockHitResult blockHit = level.clip(
                new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 limit = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

        AABB searchBox = new AABB(start, limit).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, player, start, limit, searchBox,
                target -> target.isPickable() && !target.isSpectator() && target != player);

        Vec3 impact = limit;
        if (entityHit != null) {
            impact = entityHit.getLocation();
            hitEntity(level, player, entityHit.getEntity(), impact);
        } else if (blockHit.getType() == HitResult.Type.BLOCK) {
            hitBlock(level, blockHit);
        }

        // Muzzle flash, smoke and the shot itself.
        Vec3 muzzle = start.add(dir.scale(1.4D)).add(0.0D, -0.15D, 0.0D);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.03D, 0.03D, 0.03D, 0.01D);
        level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 2, 0.05D, 0.05D, 0.05D, 0.005D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.AKM_SHOT.get(), SoundSource.PLAYERS, 1.6F, 0.95F + random.nextFloat() * 0.1F);

        // Tracer: a thin trail of sparks along the path.
        double length = start.distanceTo(impact);
        int sparks = 0;
        for (double d = 3.0D; d < Math.min(length, 70.0D) && sparks < 22; d += 3.0D, sparks++) {
            Vec3 p = start.add(dir.scale(d));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.1D, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private void hitEntity(ServerLevel level, Player player, Entity target, Vec3 impact) {
        boolean headshot = target instanceof LivingEntity living && impact.y >= living.getEyeY() - 0.15D;
        float damage = DAMAGE * (headshot ? HEADSHOT_MULTIPLIER : 1.0F);

        // Full-auto must not be blocked by the invulnerability frames of the victim.
        target.invulnerableTime = 0;
        target.hurt(level.damageSources().playerAttack(player), damage);

        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, impact.x, impact.y, impact.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        if (player instanceof ServerPlayer serverPlayer && target instanceof LivingEntity) {
            // Hit marker sound for the shooter.
            serverPlayer.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5F,
                    headshot ? 1.5F : 1.0F);
        }
    }

    private void hitBlock(ServerLevel level, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Vec3 p = hit.getLocation();
        // Bullets smash glass.
        float hardness = state.getDestroySpeed(level, pos);
        if (state.getSoundType() == net.minecraft.world.level.block.SoundType.GLASS && hardness >= 0.0F && hardness <= 0.6F) {
            level.destroyBlock(pos, false);
            return;
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                p.x, p.y, p.z, 8, 0.05D, 0.05D, 0.05D, 0.12D);
        level.playSound(null, p.x, p.y, p.z, state.getSoundType().getHitSound(),
                SoundSource.BLOCKS, 0.7F, 1.3F);
    }

    // ------------------------------------------------------------------
    // Reloading
    // ------------------------------------------------------------------

    /** Called on the server when the player presses R. */
    public void startReload(ServerPlayer player, ItemStack stack) {
        if (isReloading(stack) || getAmmo(stack) >= MAGAZINE_SIZE) {
            return;
        }
        if (!player.getAbilities().instabuild && countCartridges(player) <= 0) {
            return;
        }
        player.stopUsingItem();
        setReloadTicks(stack, RELOAD_TICKS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.AKM_RELOAD.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !isReloading(stack) || !(entity instanceof ServerPlayer player)) {
            return;
        }
        // Switching to another slot cancels the reload.
        if (!selected) {
            setReloadTicks(stack, 0);
            return;
        }
        int left = getReloadTicks(stack) - 1;
        setReloadTicks(stack, left);
        if (left <= 0) {
            finishReload(player, stack);
        }
    }

    private void finishReload(ServerPlayer player, ItemStack stack) {
        int needed = MAGAZINE_SIZE - getAmmo(stack);
        int loaded;
        if (player.getAbilities().instabuild) {
            loaded = needed;
        } else {
            loaded = takeCartridges(player, needed);
        }
        setAmmo(stack, getAmmo(stack) + loaded);
    }

    public static int countCartridges(Player player) {
        int total = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.CARTRIDGE.get())) {
                total += s.getCount();
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(ModItems.CARTRIDGE.get())) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static int takeCartridges(Player player, int amount) {
        int taken = 0;
        for (ItemStack s : player.getInventory().items) {
            if (taken >= amount) {
                break;
            }
            if (s.is(ModItems.CARTRIDGE.get())) {
                int n = Math.min(s.getCount(), amount - taken);
                s.shrink(n);
                taken += n;
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (taken >= amount) {
                break;
            }
            if (s.is(ModItems.CARTRIDGE.get())) {
                int n = Math.min(s.getCount(), amount - taken);
                s.shrink(n);
                taken += n;
            }
        }
        return taken;
    }

    // ------------------------------------------------------------------
    // Ammo bar and animation behaviour
    // ------------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (isReloading(stack)) {
            return Math.round(13.0F * (1.0F - getReloadTicks(stack) / (float) RELOAD_TICKS));
        }
        return Math.round(13.0F * getAmmo(stack) / (float) MAGAZINE_SIZE);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (isReloading(stack)) {
            return 0xFFD040;
        }
        return getAmmo(stack) <= 5 ? 0xE04030 : 0xE8A33A;
    }

    /** Ammo changes every shot; this must not replay the "item swapped" animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    /** Ammo changes every shot; this must not interrupt holding the trigger. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() == newStack.getItem();
    }

    /** The left mouse button is used for aiming, so the rifle never breaks blocks. */
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }
}
