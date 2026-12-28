import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Compile the V6 sheet into inset enamel badges at native pixel density. */
class PackBadges {
    // Relief levels from the shaded return (1) to the polished edge (5).
    // Both arrows are lit from above left even though their tips oppose.
    private static String[] relief(String mark) {
        return switch (mark) {
            case "send" -> new String[]{"..........",".....4....",".....54...",".....434..","5444433334","4333322221","211112221.",".....221..",".....21...",".....1...."};
            case "receive" -> new String[]{"..........","....4.....","...54.....","..532.....","4433445444","4333322222",".322211111","..321.....","...21.....","....1....."};
            case "bolt" -> new String[]{".....5444.","....5432..","...4432...","..5432....",".44334443.","21113232..","....432...","...432....","...32.....","..31......"};
            case "drop" -> new String[]{"....4.....","....53....","...5432...","..543332..",".45333332.",".54333222.",".43332242.",".33222431.","..322231..","...2111..."};
            case "parcel" -> new String[]{"..........","5444554443","4332543322","4322542222","2111111111","5444554443","4332543322","4322412222","4322222221","2111111111"};
            default -> null;
        };
    }

    private static int mix(int a, int b, int percent) {
        int out = 0;
        for (int shift=0; shift<=16; shift+=8) {
            out |= (((a >> shift & 255)*(100-percent)+(b >> shift & 255)*percent)/100) << shift;
        }
        return out;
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
            var mask=relief(mark);
            var out=new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
            for (int y=0;y<16;y++) for(int x=0;x<16;x++) {
                int dx=Math.min(x,15-x), dy=Math.min(y,15-y);
                int metal=rim.getRGB(x,y);
                int pixel=mix(plate.getRGB(x,y),metal,10);
                if(Math.min(dx,dy)==1) pixel=mix(metal,y==1||x==1?0xaabacf:0x000919,35);
                if(Math.min(dx,dy)==2) pixel=mix(pixel,y==2||x==2?0x000412:metal,38);
                if(dx==2 && dy==2) pixel=mix(fastener.getRGB(x,y),metal,35);
                out.setRGB(x,y,pixel);
            }
            for(int y=3;y<=12;y++) for(int x=3;x<=12;x++) {
                int source=tile.getRGB(x,y);
                if(mask!=null) {
                    int level=mask[y-3].charAt(x-3)-'0';
                    if(level<1) continue;
                    int enamel=tile.getRGB(7,7);
                    int warm=mark.equals("bolt")||mark.equals("parcel")?0xff8c18:0x230d34;
                    source=switch(level) {
                        case 1 -> mix(mix(enamel,warm,40),0x140b19,54);
                        case 2 -> mix(mix(enamel,warm,28),0x160c16,22);
                        case 3 -> enamel;
                        case 4 -> mix(enamel,0xfff5cf,33);
                        default -> mix(enamel,0xfffaec,78);
                    };
                } else if(value(source)<105) continue;
                out.setRGB(x+1,y+1,0x040713);
                out.setRGB(x,y,source);
            }
            ImageIO.write(out,"png",new File(args[1],mark+".png"));
        }
    }
}
