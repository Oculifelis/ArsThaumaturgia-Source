package com.arsthaumaturgia;

import com.arsthaumaturgia.client.PechRecolor;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import javax.imageio.ImageIO;
import net.neoforged.fml.ModList;

/** The in-game Pech recolor against tools/art/pech_familiar.py, by the checksums that script prints. */
final class PechRecolorSelfTest {
    private static final String COLORS = "d5da3ce3e0cf8ad9329cdf4e636a3edb9e5e4c8964f98eae9032e249db1a7629";
    private static final String SOURCE = "c4b67832137dbdf3ba625fe4312ae4696bf73b4e4cfb0e720fab565ca15f1c9a";
    private static final String TEXTURE = "d73f9fb61d49eef656fbc4ccc621e97cb4a307fc20ab17457416e1834221ab3c";

    private PechRecolorSelfTest() {}

    static void run(List<String> failures) {
        try {
            MessageDigest colors = MessageDigest.getInstance("SHA-256");
            for (int r = 0; r < 256; r += 5) {
                for (int g = 0; g < 256; g += 5) {
                    for (int b = 0; b < 256; b += 5) add(colors, PechRecolor.recolor(r << 16 | g << 8 | b));
                }
            }
            if (!hex(colors).equals(COLORS)) failures.add("pech recolor: the color table is not the one of pech_familiar.py");

            if (PechRecolorSelfTest.class.getResource("/assets/ars_thaumaturgia/textures/entity/familiar_pech.png") != null) {
                failures.add("pech recolor: the recolored texture is back in our own files");
            }

            BufferedImage image;
            var file = ModList.get().getModFileById("thaumaturge").getFile().findResource("assets", "thaumaturge", "textures", "entity", "pech_thaum.png");
            try (InputStream in = Files.newInputStream(file)) {
                image = ImageIO.read(in);
            }
            if (!digest(image, false).equals(SOURCE)) {
                // another Thaumaturge build may draw its Pech anew; the color table above still holds then
                ArsThaumaturgia.LOGGER.warn("SELFTEST pech recolor: Thaumaturge's texture changed, so only the color table was compared");
            } else if (!digest(image, true).equals(TEXTURE)) {
                failures.add("pech recolor: the texture is not the one pech_familiar.py makes");
            } else {
                ArsThaumaturgia.LOGGER.info("SELFTEST pech recolor: color table and texture match pech_familiar.py");
            }
        } catch (Exception e) {
            failures.add("pech recolor: " + e);
        }
    }

    private static String digest(BufferedImage image, boolean recolor) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                add(digest, recolor && argb >>> 24 != 0 ? PechRecolor.recolor(argb) : argb);
                digest.update((byte) (argb >>> 24));
            }
        }
        return hex(digest);
    }

    private static void add(MessageDigest digest, int rgb) {
        digest.update((byte) (rgb >> 16));
        digest.update((byte) (rgb >> 8));
        digest.update((byte) rgb);
    }

    private static String hex(MessageDigest digest) {
        return HexFormat.of().formatHex(digest.digest());
    }
}
