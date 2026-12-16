package com.questiverso.media;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.questiverso.config.InvalidFieldException;

@Component
class ImageProcessor {

	static final long MAX_PIXELS = 50_000_000L;

	private static final int MAX_SIDE = 12_000;

	private static final Set<String> FORMATS = Set.of("jpeg", "png");

	private static final Color BACKGROUND = new Color(0x0c1211);

	private static final float QUALITY = 0.85f;

	Processed process(byte[] input, MediaPurpose purpose) {
		try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
			ImageReader reader = readerFor(stream);
			try {
				reader.setInput(stream, true, true);
				int width = reader.getWidth(0);
				int height = reader.getHeight(0);
				if (width > MAX_SIDE || height > MAX_SIDE || (long) width * height > MAX_PIXELS) {
					throw invalid("Esta imagem é grande demais. Use uma de até 12000 pixels de lado");
				}
				ImageReadParam param = reader.getDefaultReadParam();
				int step = Math.max(1, Math.min(width, height) / (purpose.maxSide() * 2));
				param.setSourceSubsampling(step, step, 0, 0);
				return encode(fit(reader.read(0, param), purpose));
			}
			finally {
				reader.dispose();
			}
		}
		catch (IOException | RuntimeException ex) {
			if (ex instanceof InvalidFieldException invalid) {
				throw invalid;
			}
			throw invalid("Não conseguimos ler esta imagem. Envie um arquivo JPEG ou PNG");
		}
	}

	private static ImageReader readerFor(ImageInputStream stream) throws IOException {
		if (stream == null) {
			throw invalid("Não conseguimos ler esta imagem. Envie um arquivo JPEG ou PNG");
		}
		Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
		while (readers.hasNext()) {
			ImageReader reader = readers.next();
			if (FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
				return reader;
			}
			reader.dispose();
		}
		throw invalid("Envie uma imagem JPEG ou PNG");
	}

	private static BufferedImage fit(BufferedImage source, MediaPurpose purpose) {
		int x = 0;
		int y = 0;
		int width = source.getWidth();
		int height = source.getHeight();
		if (purpose.square()) {
			int side = Math.min(width, height);
			x = (width - side) / 2;
			y = (height - side) / 2;
			width = side;
			height = side;
		}
		double scale = Math.min(1.0, (double) purpose.maxSide() / Math.max(width, height));
		int targetWidth = Math.max(1, (int) Math.round(width * scale));
		int targetHeight = Math.max(1, (int) Math.round(height * scale));
		BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = target.createGraphics();
		try {
			graphics.setColor(BACKGROUND);
			graphics.fillRect(0, 0, targetWidth, targetHeight);
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			graphics.drawImage(source, 0, 0, targetWidth, targetHeight, x, y, x + width, y + height, null);
		}
		finally {
			graphics.dispose();
		}
		return target;
	}

	private static Processed encode(BufferedImage image) throws IOException {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
			writer.setOutput(output);
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(QUALITY);
			writer.write(null, new IIOImage(image, null, null), param);
		}
		finally {
			writer.dispose();
		}
		return new Processed(bytes.toByteArray(), image.getWidth(), image.getHeight());
	}

	private static InvalidFieldException invalid(String message) {
		return new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", message);
	}

	record Processed(byte[] bytes, int width, int height) {
	}

}
