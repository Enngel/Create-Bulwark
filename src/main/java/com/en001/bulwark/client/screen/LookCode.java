package com.en001.bulwark.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.CRC32;

public final class LookCode {
    public record Look(String style, int color, double opacity, double speed, double scale) {
    }

    private LookCode() {
    }

    public static String encode(Look l) {
        JsonObject o = new JsonObject();
        o.addProperty("s", l.style() == null ? "" : l.style());
        o.addProperty("c", l.color());
        o.addProperty("o", l.opacity());
        o.addProperty("v", l.speed());
        o.addProperty("z", l.scale());
        byte[] json = o.toString().getBytes(StandardCharsets.UTF_8);
        CRC32 crc = new CRC32();
        crc.update(json);
        return "BWK1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(json) + "." + Long.toHexString(crc.getValue());
    }

    public static Look decode(String code) {
        try {
            String c = code == null ? "" : code.trim();
            if (!c.startsWith("BWK1:")) {
                return null;
            }
            String body = c.substring(5);
            int dot = body.lastIndexOf('.');
            byte[] json = Base64.getUrlDecoder().decode(body.substring(0, dot));
            CRC32 crc = new CRC32();
            crc.update(json);
            if (!Long.toHexString(crc.getValue()).equals(body.substring(dot + 1).toLowerCase(Locale.ROOT))) {
                return null;
            }
            JsonObject o = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
            return new Look(o.get("s").getAsString(), o.get("c").getAsInt(), o.get("o").getAsDouble(), o.get("v").getAsDouble(),
                    o.get("z").getAsDouble());
        } catch (Exception e) {
            return null;
        }
    }
}
