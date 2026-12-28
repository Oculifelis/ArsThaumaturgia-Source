package com.arsthaumaturgia.client;

import com.arsthaumaturgia.critter.FamiliarPech;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor;

import java.io.IOException;

/**
 * The Pech familiar's texture, recolored in memory from the mage Pech texture that Thaumaturge or a resource pack
 * supplies. The texture manager loads it again on every resource reload. A pack that has its own file at
 * {@link FamiliarPech#TEXTURE} is used as it is. With no source at all the game shows its missing texture.
 */
public final class PechFamiliarTexture extends SimpleTexture {
    public static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/entity/pech_thaum.png");

    public PechFamiliarTexture() {
        super(FamiliarPech.TEXTURE);
    }

    @Override
    protected TextureImage getTextureImage(ResourceManager resources) {
        if (resources.getResource(location).isPresent()) return super.getTextureImage(resources);
        TextureImage source = TextureImage.load(resources, SOURCE);
        try {
            NativeImage image = source.getImage();
            image.applyToAllPixels(PechFamiliarTexture::recolor);
        } catch (IOException missing) {
            // the texture manager logs it and falls back to the missing texture
        }
        return source;
    }

    private static int recolor(int abgr) {
        int alpha = FastColor.ABGR32.alpha(abgr);
        if (alpha == 0) return abgr;
        int rgb = PechRecolor.recolor(FastColor.ABGR32.red(abgr) << 16 | FastColor.ABGR32.green(abgr) << 8 | FastColor.ABGR32.blue(abgr));
        return FastColor.ABGR32.color(alpha, rgb & 255, rgb >> 8 & 255, rgb >> 16 & 255);
    }
}
