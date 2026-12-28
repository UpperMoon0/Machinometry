import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Pack hard-edged inlays from the original V6 materials, at native pixel density. */
class PackBadges {
    // Ten-pixel apertures leave a border even on a twelve-pixel instrument back.
    private static String[] stencil(String mark) {
        return switch (mark) {
            case "send", "receive" -> new String[]{"..........",".....#....",".....##...",".....###..","#########.","#########.",".....###..",".....##...",".....#....",".........."};
            case "bolt" -> new String[]{".....###..","....###...","...###....","..###.....",".########.","....####..","....###...","...###....","...##.....","..##......"};
            case "drop" -> new String[]{"....##....","....##....","...####...","..######..",".########.",".########.",".########.",".########.","..######..","...####..."};
            case "parcel" -> new String[]{"..........","##########","####..####","####..####","..........","####..####","####..####","####..####","##########",".........."};
            default -> null;
        };
    }

    private static int value(int rgb) {
        return Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
    }

    public static void main(String[] args) throws Exception {
        var plate = ImageIO.read(new File(args[0], "lcd.png"));
        var rim = ImageIO.read(new File(args[0], "steel.png"));
        var fastener = ImageIO.read(new File(args[0], "iron.png"));
        for (int i=2; i<args.length; i++) {
            String mark=args[i];
            var tile=ImageIO.read(new File(args[0], mark+".png"));
            var mask=stencil(mark);
            var out=new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
            for (int y=0;y<16;y++) for(int x=0;x<16;x++) {
                int dx=Math.min(x,15-x), dy=Math.min(y,15-y);
                int pixel=plate.getRGB(x,y);
                if(Math.min(dx,dy)==1) pixel=rim.getRGB(x,y);
                if(dx==2 && dy==2) pixel=fastener.getRGB(x,y);
                if(dx>=3 && dy>=3) {
                    int source=tile.getRGB(x,y);
                    if(mask!=null) {
                        int u=mark.equals("receive") ? 12-x : x-3;
                        if(mask[y-3].charAt(u)=='#') {
                            // Sample the solid centre of the enamel, never its blended edge.
                            source=tile.getRGB(7,7);
                            if(mark.equals("bolt")) source=tile.getRGB(7,8);
                            if(mark.equals("parcel")) source=tile.getRGB(4,5);
                            pixel=source;
                        }
                    } else if(value(source)>=100) {
                        // Snap faint edge samples to the plate, retain the V6 interior colours.
                        pixel=source;
                    }
                }
                out.setRGB(x,y,pixel);
            }
            ImageIO.write(out,"png",new File(args[1],mark+".png"));
        }
    }
}
