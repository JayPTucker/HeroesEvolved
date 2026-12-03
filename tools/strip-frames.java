import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Cuts chosen frames out of a motion strip (tools/motion-preview.init.gradle) and lays them side by side at full size,
 * so a few frames can be looked at closely instead of the whole strip shrunk to fit.
 *
 *   java tools/strip-frames.java STRIP.png OUT.png FRAMES_PER_ROW FRAME FRAME ...
 *
 * Frames count from 0. Both rows (side and three-quarters, or empty hand and sword) come out together.
 */
public class StripFrames {
    public static void main(String[] a) throws Exception {
        if (a.length < 4) {
            System.out.println("java tools/strip-frames.java STRIP.png OUT.png FRAMES_PER_ROW FRAME [FRAME...]");
            return;
        }
        BufferedImage strip = ImageIO.read(new File(a[0]));
        int width = strip.getWidth() / Integer.parseInt(a[2]), height = strip.getHeight(), n = a.length - 3;
        BufferedImage out = new BufferedImage(width * n, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        for (int i = 0; i < n; i++)
            g.drawImage(strip.getSubimage(Integer.parseInt(a[3 + i]) * width, 0, width, height), i * width, 0, null);
        g.dispose();
        ImageIO.write(out, "png", new File(a[1]));
    }
}
