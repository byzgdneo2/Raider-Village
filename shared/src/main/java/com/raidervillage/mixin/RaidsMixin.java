package com.raidervillage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.raidervillage.RaiderVillageData;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;

@Mixin(Raids.class)
public class RaidsMixin {
	@Inject(method = "createOrExtendRaid", at = @At("HEAD"), cancellable = true)
	private void raidervillage$blockRaid(ServerPlayer player, BlockPos pos, CallbackInfoReturnable<Raid> cir) {
		if (player.level() instanceof ServerLevel level && RaiderVillageData.get(level).isOccupied(pos)) {
			cir.setReturnValue(null);
		}
	}
}
