package me.zyouime.mre.msdf;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.Getter;
import org.joml.Matrix4f;

import com.mojang.renderpearl.api.textures.GpuTexture;

import me.zyouime.mre.msdf.FontData.AtlasData;
import me.zyouime.mre.msdf.FontData.GlyphData;
import me.zyouime.mre.msdf.FontData.MetricsData;
import me.zyouime.mre.providers.ResourceProvider;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

public final class MsdfFont {

	private final String name;
	@Getter
	private final AbstractTexture texture;
	private final AtlasData atlas;
	private final MetricsData metrics;
	private final Map<Integer, MsdfGlyph> glyphs;
	private final Map<Integer, Map<Integer, Float>> kernings;

	private MsdfFont(String name, AbstractTexture texture, AtlasData atlas, MetricsData metrics, Map<Integer, MsdfGlyph> glyphs, Map<Integer, Map<Integer, Float>> kernings) {
		this.name = name;
		this.texture = texture;
		this.atlas = atlas;
		this.metrics = metrics;
		this.glyphs = glyphs;
		this.kernings = kernings;
	}

	public boolean hasVisibleGlyph(String text) {
		for (int i = 0; i < text.length();) {
			int code = text.codePointAt(i);
			MsdfGlyph glyph = glyphs.get(code);
			if (glyph != null && glyph.isVisible()) return true;
			i += Character.charCount(code);
		}
		return false;
	}

	public GpuTexture getGlTexture() {
		return this.texture.getTexture();
	}
	
	public void applyGlyphs(Matrix4f matrix, VertexConsumer consumer, String text, float size, float thickness, float spacing, float x, float y, float z, int color) {
		int prevChar = -1;
		for (int i = 0; i < text.length();) {
			int codePoint = text.codePointAt(i);
			i += Character.charCount(codePoint);
			MsdfGlyph glyph = this.glyphs.get(codePoint);
			
			if (glyph == null) continue;

			Map<Integer, Float> kerning = this.kernings.get(prevChar);
			if (kerning != null) {
				x += kerning.getOrDefault(codePoint, 0.0f) * size;
			}

			x += glyph.apply(matrix, consumer, size, x, y, z, color) + thickness + spacing;
			prevChar = codePoint;
		}
	}
	
	public float getWidth(String text, float size) {
		int prevChar = -1;
		float width = 0.0f;
		for (int i = 0; i < text.length();) {
			int codePoint = text.codePointAt(i);
			i += Character.charCount(codePoint);
			MsdfGlyph glyph = this.glyphs.get(codePoint);
			
			if (glyph == null)
				continue;
			
			Map<Integer, Float> kerning = this.kernings.get(prevChar);
			if (kerning != null) {
				width += kerning.getOrDefault(codePoint, 0.0f) * size;
			}
			
			width += glyph.getWidth(size);
			prevChar = codePoint;
		}
		
		return width;
	}
	
	public String getName() {
		return this.name;
	}
	
	public AtlasData getAtlas() {
		return this.atlas;
	}
	
	public MetricsData getMetrics() {
		return this.metrics;
	}
	
	public static MsdfFont.Builder builder() {
		return new Builder();
	}
	
	public static class Builder {
		
		private String name = "?";
		private Identifier dataIdentifier;
		private Identifier atlasIdentifier;
		
		private Builder() {}
		
		public MsdfFont.Builder name(String name) {
			this.name = name;
			return this;
		}
		
		public MsdfFont.Builder data(String dataFileName) {
			this.dataIdentifier = Identifier.fromNamespaceAndPath("mre", "fonts/" + dataFileName + ".json");
			return this;
		}
		
		public MsdfFont.Builder atlas(String atlasFileName) {
			this.atlasIdentifier = Identifier.fromNamespaceAndPath("mre", "fonts/" + atlasFileName + ".png");
			return this;
		}
		
		public MsdfFont build() {
			FontData data = ResourceProvider.fromJsonToInstance(this.dataIdentifier, FontData.class);
			AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(this.atlasIdentifier);
			
			if (data == null) {
				throw new RuntimeException("Failed to read font data file: " + this.dataIdentifier +
						"; Are you sure this is json file? Try to check the correctness of its syntax.");
			}
			
			float aWidth = data.atlas().width();
			float aHeight = data.atlas().height();
			Map<Integer, MsdfGlyph> glyphs = data.glyphs().stream()
					.collect(Collectors.<GlyphData, Integer, MsdfGlyph>toMap(
                            GlyphData::unicode,
							(glyphData) -> new MsdfGlyph(glyphData, aWidth, aHeight)
					));
	
			Map<Integer, Map<Integer, Float>> kernings = new HashMap<>();
			if (data.kernings() != null) {
				for (var kerning : data.kernings()) {
					kernings.computeIfAbsent(kerning.leftChar(), k -> new HashMap<>())
							.put(kerning.rightChar(), kerning.advance());
				}
			}

			return new MsdfFont(this.name, texture, data.atlas(), data.metrics(), glyphs, kernings);
		}

	}

}