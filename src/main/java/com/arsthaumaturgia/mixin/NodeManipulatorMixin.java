package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.SourcebloomNodes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When a Sourcebloom node focus finishes its work, the node below is marked as a Sourcebloom node. */
@Pseudo
@Mixin(targets = "com.thaumaturgicbases.node.NodeManipulatorBlockEntity", remap = false)
public abstract class NodeManipulatorMixin {
    @Shadow
    private ItemStack focus;

    @Inject(method = "finish", at = @At("HEAD"), require = 0)
    private void ars_thaumaturgia$markSourcebloom(CallbackInfo ci) {
        if (focus == null || focus.isEmpty()) return;
        if (!com.arsthaumaturgia.compat.OptionalCompat.active(com.arsthaumaturgia.compat.OptionalCompat.BASES)) return;
        ResourceLocation id = com.arsthaumaturgia.compat.bases.BasesCompat.focusId(focus);
        if (id == null || !id.equals(com.arsthaumaturgia.ArsThaumaturgia.id("sourcebloom"))) return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() == null) return;
        BlockEntity node = self.getLevel().getBlockEntity(self.getBlockPos().below());
        if (node == null) return;
        node.getPersistentData().putBoolean(SourcebloomNodes.MARK, true);
        node.setChanged();
    }
}
