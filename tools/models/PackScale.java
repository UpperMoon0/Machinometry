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

    // Sample every inlay at its original coordinates on the tile.
    private static BufferedImage dial(File root, String name) throws Exception {
        String[] materials = switch (name) {
            case "brass_dial" -> new String[]{"lcd", "gilt", "andesite", "ivory"};
            case "teal_dial" -> new String[]{"lcd", "armor", "turquoise", "louvers"};
            case "violet_dial" -> new String[]{"voidstone", "quartz", "fluix", "crystal"};
            case "cyan_dial" -> new String[]{"lcd", "porcelain", "titanium", "azure"};
            default -> null;
        };
        if (materials == null) return tile(root, name);
        var tiles = new BufferedImage[4];
        for (int i=0; i<4; i++) tiles[i] = tile(root, materials[i]);
        var result = new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
        for (int y=0; y<16; y++) for (int x=0; x<16; x++) {
            int a=Math.min(x,15-x), b=Math.min(y,15-y);
            int edge=Math.min(a,b), diagonal=a+b;
            int layer = switch (name) {
                case "brass_dial" -> {
                    int r=(15-2*x)*(15-2*x)+(15-2*y)*(15-2*y);
                    yield a==3 && b==3 ? 2 : r>=145 ? 1 : r>=119 ? 2 : 0;
                }
                case "teal_dial" -> a==1 || (b==1 && a>4) ? 2 :
                        diagonal<=6 || b==1 ? 1 : y>=12 && a<6 ? 3 : 0;
                case "violet_dial" -> a==2 && b==2 ? 3 :
                        edge==1 && diagonal<7 ? 1 : diagonal<=6 || edge==1 ? 2 : 0;
                case "cyan_dial" -> y==13 && (a==3 || a==4) ? 3 :
                        b==1 || (b==2 && a<5) ? 1 : a==1 || b==2 ? 2 : 0;
                default -> throw new IllegalArgumentException(name);
            };
            result.setRGB(x,y,tiles[layer].getRGB(x,y));
        }
        return result;
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        var scale = dial(root, args[1]);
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
