package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.MobBucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MobBucketItem.class)
public interface MobBucketAccess {
    // Forge adds this protected getter for the entity supplier.
    @Invoker(value = "getFishType", remap = false)
    EntityType<?> noonworld$containedType();
}
