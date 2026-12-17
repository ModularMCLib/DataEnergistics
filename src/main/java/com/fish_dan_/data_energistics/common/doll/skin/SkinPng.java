package com.fish_dan_.data_energistics.common.doll.skin;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.imageio.ImageIO;

public record SkinPng(String hash, byte[] bytes) {

    public static final int MAX_BYTES = 1024 * 1024;
    public static final int CHUNK_BYTES = 24 * 1024;
    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;
    // Source rectangle, size, and destination offset for the missing left leg and arm.
    private static final int[][] LEFT_LIMB_FACES = {
            { 4, 16, 4, 4, 16, 32 }, { 8, 16, 4, 4, 16, 32 },
            { 0, 20, 4, 12, 24, 32 }, { 4, 20, 4, 12, 16, 32 },
            { 8, 20, 4, 12, 8, 32 }, { 12, 20, 4, 12, 16, 32 },
            { 44, 16, 4, 4, -8, 32 }, { 48, 16, 4, 4, -8, 32 },
            { 40, 20, 4, 12, 0, 32 }, { 44, 20, 4, 12, -8, 32 },
            { 48, 20, 4, 12, -16, 32 }, { 52, 20, 4, 12, -8, 32 }
    };

    public static SkinPng read(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            return decode(input.readNBytes(MAX_BYTES + 1));
        }
    }

    public static SkinPng decode(byte[] bytes) throws IOException {
        var size = dimensions(bytes);
        int width = size.width();
        boolean legacy = size.height() != width;
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
        if (source == null) throw new IOException("Unreadable skin PNG");
        BufferedImage normalized = new BufferedImage(width, width, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = normalized.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
            if (legacy) {
                for (int[] face : LEFT_LIMB_FACES) {
                    int x = face[0], y = face[1], w = face[2], h = face[3];
                    int destX = x + face[4], destY = y + face[5];
                    graphics.drawImage(source, destX + w, destY, destX, destY + h, x, y, x + w, y + h, null);
                }
            }
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(normalized, "png", output)) throw new IOException("PNG writer unavailable");
        byte[] png = output.toByteArray();
        return new SkinPng(hash(png), png);
    }

    /** Bounds the pixel allocation before a decoder opens a received or cached image. */
    public static void validateHeader(byte[] bytes) throws IOException {
        dimensions(bytes);
    }

    private static Dimensions dimensions(byte[] bytes) throws IOException {
        if (bytes.length < 33 || bytes.length > MAX_BYTES) throw new IOException("Invalid skin PNG length");
        ByteBuffer header = ByteBuffer.wrap(bytes);
        if (header.getLong() != PNG_SIGNATURE || header.getInt() != 13 || header.getInt() != 0x49484452) {
            throw new IOException("Expected a PNG with an IHDR header");
        }
        int width = header.getInt();
        int height = header.getInt();
        boolean legacy = width == 64 && height == 32;
        if (!legacy && (width != height || (width != 64 && width != 128 && width != 256))) {
            throw new IOException("Unsupported skin PNG dimensions: " + width + "x" + height);
        }
        return new Dimensions(width, height);
    }

    public static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private record Dimensions(int width, int height) {}
}
