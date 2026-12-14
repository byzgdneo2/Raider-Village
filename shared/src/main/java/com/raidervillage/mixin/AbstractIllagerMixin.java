package com.raidervillage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.illager.AbstractIllager;

@Mixin(AbstractIllager.class)
public class AbstractIllagerMixin {
	// 原版在这里用 isBaby() 把小村民排除在可攻击目标之外，这里让该判断恒为 false，其余逻辑不变。
	@Redirect(method = "canAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isBaby()Z"))
	private boolean raidervillage$allowBabyVillagers(LivingEntity target) {
		return false;
	}
}
