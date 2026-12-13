package com.raidervillage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.raidervillage.RaiderVillageManager;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;

@Mixin(Raid.class)
public class RaidMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void raidervillage$checkCapture(ServerLevel level, CallbackInfo ci) {
		RaiderVillageManager.tryCapture(level, (Raid) (Object) this);
	}
}
