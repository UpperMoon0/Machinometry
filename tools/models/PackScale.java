import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Map;

/** Assemble the scale and grade native V6 materials without resampling UVs. */
class PackScale {
    // Midtones for the same named stock across the four workshops. Bright
    // signal colours belong on lamps and the scale, never on entire housings.
    private static final Map<String, int[]> FINISH = Map.ofEntries(
        //                       brass   alloy   quartz  ceramic
        Map.entry("lime",   new int[]{0x70887b,0x88bc94,0x88b7bb,0x729bab}),
        Map.entry("ready",  new int[]{0x768c83,0x538e86,0x6695a1,0x638fa2}),
        Map.entry("cyan",   new int[]{0x60858c,0x5495ad,0x739fc5,0x50a2ca}),
        Map.entry("teal",   new int[]{0x49746e,0x347b7a,0x567e95,0x417c92}),
        Map.entry("violet", new int[]{0x76665e,0x686788,0x736398,0x677691}),
        Map.entry("gilt",   new int[]{0xc2954c,0xad9565,0xb69e85,0x91a5ae}),
        Map.entry("copper", new int[]{0xa86542,0x916650,0x947c91,0x778597}),
        Map.entry("ivory",  new int[]{0xd6c8a6,0xaab9bd,0xd4cfdd,0xc6d6dd}),
        Map.entry("iron",   new int[]{0x929291,0x8197a2,0x8e8ca4,0x8696a9})
    );

    private static int midtone(String dial, String name) {
        int family = switch (dial) {
            case "brass_dial" -> 0;
            case "teal_dial" -> 1;
            case "violet_dial" -> 2;
            case "cyan_dial" -> 3;
            default -> -1;
        };
        if (family < 0) return -1;
        if (FINISH.containsKey(name)) return FINISH.get(name)[family];
        return switch (name) {
            case "walnut" -> 0x704835;
            case "turquoise" -> 0x298684;
            case "crystal" -> 0x8665b1;
            case "fluix" -> 0x524076;
            case "voidstone" -> 0x302840;
            case "quartz" -> 0xd1ccd9;
            case "azure" -> 0x409bc5;
            default -> -1;
        };
    }

    private static int luma(int pixel) {
        return ((pixel >> 16 & 255)*54 + (pixel >> 8 & 255)*183 + (pixel & 255)*19) >> 8;
    }

    // Keep the grain at its original coordinates, compressing extreme highlights.
    private static void grade(BufferedImage source, int target) {
        if (target < 0) return;
        int sum = 0;
        for (int y=0;y<16;y++) for (int x=0;x<16;x++) sum += luma(source.getRGB(x,y));
        for (int y=0;y<16;y++) for (int x=0;x<16;x++) {
            int delta = (luma(source.getRGB(x,y)) - sum/256)*3/4;
            int shade = Math.clamp(delta, -32, 38);
            source.setRGB(x,y,0xff000000 | (target + shade*0x010101));
        }
    }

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
            case "violet_dial" -> new String[]{"lcd", "quartz", "fluix", "crystal"};
            case "cyan_dial" -> new String[]{"lcd", "porcelain", "titanium", "azure"};
            default -> null;
        };
        if (materials == null) return tile(root, name);
        var tiles = new BufferedImage[4];
        for (int i=0; i<4; i++) {
            tiles[i] = tile(root, materials[i]);
            grade(tiles[i], midtone(name, materials[i]));
        }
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
                case "violet_dial" -> edge==1 && diagonal<6 ? 1 :
                        edge==1 ? 2 : a==2 && b==2 ? 3 : 0;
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
        if (args[2].equals("--materials")) {
            for (int i=4; i<args.length; i++) {
                var stock = tile(root,args[i]);
                int tone = midtone(args[1],args[i]);
                if (tone < 0) continue;
                grade(stock,tone);
                ImageIO.write(stock,"png",new File(args[3],args[i]+".png"));
            }
            return;
        }
        var scale = dial(root, args[1]);
        var normal = tile(root, args[2]);
        // Keep graduations brighter than the surrounding metal.
        if (args[1].equals("teal_dial")) grade(normal, 0x9bdbae);
        if (args[1].equals("violet_dial")) grade(normal, 0xc2b2e3);
        var high = tile(root, args[3]);
        for (int i = 5; i < args.length; i += 2) {
            int x = Integer.parseInt(args[i]), y = Integer.parseInt(args[i+1]);
            // The original north-facing inlays use UV [7,7,8,8].
            scale.setRGB(15 - x, 15 - y, (x <= 3 && y <= 7 ? high : normal).getRGB(7, 7));
        }
        if (!ImageIO.write(scale, "png", new File(args[4]))) throw new IllegalStateException();
    }
}
