package com.raidervillage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.raidervillage.RaiderVillageManager;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.raid.Raider;

@Mixin(Raider.class)
public class RaiderMixin {
	@Inject(method = "die", at = @At("HEAD"))
	private void raidervillage$onDeath(DamageSource source, CallbackInfo ci) {
		RaiderVillageManager.onRaiderDeath((Raider) (Object) this);
	}
}
