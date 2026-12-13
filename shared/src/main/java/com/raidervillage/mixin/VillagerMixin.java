package com.raidervillage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.raidervillage.RaiderVillageData;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;

@Mixin(Villager.class)
public class VillagerMixin {
	@Inject(method = "spawnGolemIfNeeded", at = @At("HEAD"), cancellable = true)
	private void raidervillage$blockGolem(ServerLevel level, long time, int count, CallbackInfo ci) {
		if (RaiderVillageData.get(level).isOccupied(((Villager) (Object) this).blockPosition())) {
			ci.cancel();
		}
	}
}
