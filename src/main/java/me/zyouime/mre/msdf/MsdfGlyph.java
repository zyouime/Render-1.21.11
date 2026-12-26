package me.zyouime.mre.msdf;

import org.joml.Matrix4f;

import me.zyouime.mre.msdf.FontData.BoundsData;
import me.zyouime.mre.msdf.FontData.GlyphData;
import com.mojang.blaze3d.vertex.VertexConsumer;

public final class MsdfGlyph {

	private final int code;
	private final float minU, maxU, minV, maxV;
	private final float advance, leftPosition, topPosition, width, height;
	
	public MsdfGlyph(GlyphData data, float atlasWidth, float atlasHeight) {
		this.code = data.unicode();
		this.advance = data.advance();
		
		BoundsData atlasBounds = data.atlasBounds();
		if (atlasBounds != null) {
			this.minU = atlasBounds.left() / atlasWidth;
			this.maxU = atlasBounds.right() / atlasWidth;
			this.minV = 1.0F - atlasBounds.top() / atlasHeight;
			this.maxV = 1.0F - atlasBounds.bottom() / atlasHeight;
		} else {
			this.minU = this.maxU = this.minV = this.maxV = 0.0f;
		}

		BoundsData planeBounds = data.planeBounds();
		if (planeBounds != null) {
			this.width = planeBounds.right() - planeBounds.left();
			this.height = planeBounds.top() - planeBounds.bottom();
			this.leftPosition = planeBounds.left();
			this.topPosition = planeBounds.top();
		} else {
			this.width = this.height = this.leftPosition = this.topPosition = 0.0f;
		}
	}
	
	public float apply(Matrix4f matrix, VertexConsumer consumer, float size, float x, float y, float z, int color) {
		if (!isVisible()) return advance * size;
		x += this.leftPosition * size;
		y -= this.topPosition * size;
		float width = this.width * size;
		float height = this.height * size;
		consumer.addVertex(matrix, x, y, z).setUv(this.minU, this.minV).setColor(color);
		consumer.addVertex(matrix, x, y + height, z).setUv(this.minU, this.maxV).setColor(color);
		consumer.addVertex(matrix, x + width, y + height, z).setUv(this.maxU, this.maxV).setColor(color);
		consumer.addVertex(matrix, x + width, y, z).setUv(this.maxU, this.minV).setColor(color);
		
		return this.advance * size;
	}
	
	boolean isVisible() {
		return width > 0 && height > 0;
	}

	public float getWidth(float size) {
		return this.advance * size;
	}

	public int getCharCode() {
		return code;
	}

}