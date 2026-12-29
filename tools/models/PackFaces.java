import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.HashMap;
import javax.imageio.ImageIO;

/** Copy integer texel rectangles from the existing workshop tiles. No filtering. */
class PackFaces {
    public static void main(String[] args) throws IOException {
        var tiles = new HashMap<String,BufferedImage>();
        var input = new BufferedReader(new InputStreamReader(System.in));
        for (String file; (file = input.readLine()) != null;) {
            BufferedImage image = new BufferedImage(16,16, BufferedImage.TYPE_INT_ARGB);
            for (String line; !(line = input.readLine()).isEmpty();) {
                int sep = line.indexOf('\t');
                String path = line.substring(0, sep);
                String[] r = line.substring(sep + 1).split(" ");
                var tile = tiles.get(path);
                if (tile == null) {
                    tile = ImageIO.read(new File(path));
                    if (tile.getWidth() != 16 || tile.getHeight() != 16) throw new IOException(path);
                    tiles.put(path, tile);
                }
                int u = Integer.parseInt(r[0]), v = Integer.parseInt(r[1]);
                int x = Integer.parseInt(r[2]), y = Integer.parseInt(r[3]);
                int w = Integer.parseInt(r[4]), h = Integer.parseInt(r[5]);
                for (int j=0; j<h; j++) for (int i=0; i<w; i++)
                    image.setRGB(x+i, y+j, tile.getRGB(u+i, v+j));
            }
            ImageIO.write(image, "png", new File(file));
        }
    }
}
