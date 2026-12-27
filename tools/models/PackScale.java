import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Pack existing 1:1 V6 texture samples. No scaling, interpolation or new artwork. */
class PackScale {
    private static BufferedImage tile(File root, String name) throws Exception {
        BufferedImage image = ImageIO.read(new File(root, name + ".png"));
        if (image.getWidth() != 16 || image.getHeight() != 16)
            throw new IllegalArgumentException(name);
        return image;
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        var scale = tile(root, args[1]);
        var normal = tile(root, args[2]);
        var high = tile(root, args[3]);
        for (int i = 5; i < args.length; i += 2) {
            int x = Integer.parseInt(args[i]), y = Integer.parseInt(args[i+1]);
            // The original north-facing inlays use UV [7,7,8,8].
            scale.setRGB(15 - x, 15 - y, (x <= 3 && y <= 7 ? high : normal).getRGB(7, 7));
        }
        if (!ImageIO.write(scale, "png", new File(args[4]))) throw new IllegalStateException();
    }
}
