package alkosmen.gdx;

import com.badlogic.gdx.utils.XmlReader;
import java.util.List;

/** Reads collision shapes drawn on the Tiled collision layer. */
final class ZuevkaTiledCollisions {
    private static final float LINE_HALF_WIDTH = 3f;
    private ZuevkaTiledCollisions() { }

    static void readObject(XmlReader.Element object, float x, float y, List<float[]> result) {
        XmlReader.Element polygon = object.getChildByName("polygon");
        XmlReader.Element line = object.getChildByName("polyline");
        if (polygon != null || line != null) {
            String[] points = (polygon != null ? polygon : line).getAttribute("points").trim().split("\\s+");
            float[] vertices = new float[points.length * 2];
            double angle = Math.toRadians(object.getFloatAttribute("rotation", 0f));
            for (int i = 0; i < points.length; i++) {
                String[] pair = points[i].split(",");
                float px = Float.parseFloat(pair[0]), py = Float.parseFloat(pair[1]);
                vertices[i * 2] = x + (float)(px * Math.cos(angle) - py * Math.sin(angle));
                vertices[i * 2 + 1] = y + (float)(px * Math.sin(angle) + py * Math.cos(angle));
            }
            if (polygon != null && points.length >= 3) result.add(vertices);
            if (line != null) {
                for (int i = 0; i + 3 < vertices.length; i += 2) {
                    float dx = vertices[i + 2] - vertices[i], dy = vertices[i + 3] - vertices[i + 1];
                    float length = (float)Math.hypot(dx, dy);
                    if (length < .001f) continue;
                    float nx = -dy / length * LINE_HALF_WIDTH, ny = dx / length * LINE_HALF_WIDTH;
                    result.add(new float[]{vertices[i] + nx, vertices[i + 1] + ny,
                        vertices[i + 2] + nx, vertices[i + 3] + ny,
                        vertices[i + 2] - nx, vertices[i + 3] - ny,
                        vertices[i] - nx, vertices[i + 1] - ny});
                }
            }
        } else if (object.getFloatAttribute("width", 0f) > 0f && object.getFloatAttribute("height", 0f) > 0f) {
            float w = object.getFloatAttribute("width"), h = object.getFloatAttribute("height");
            result.add(new float[]{x,y,x+w,y,x+w,y+h,x,y+h});
        }
    }
}
