package com.tsukanix.arcanum.client.summon;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * Modèle d'une créature invoquée, lu dans {@code assets/arcanum/summon_models/<nom>.json} (même format que les raids, fabriqué
 * par {@code tools/invocations/modeles.py}). Un os « form_1_… » n'est visible que sur la variante 1.
 */
public final class SummonModel extends EntityModel<SummonRenderState> {
	public final Identifier texture;
	/** Ce qui brille dans le noir, et ce qui prend la couleur de l'équipe ; null sinon. */
	public final @Nullable Identifier glow;
	public final @Nullable Identifier team;
	private final Map<String, ModelPart> bones = new HashMap<>();
	private final Map<ModelPart, Integer> forms = new HashMap<>();

	private SummonModel(ModelPart root, String id, JsonObject json, boolean team, Function<Identifier, RenderType> type) {
		super(root, type);
		String path = "textures/entity/summon/" + id;
		texture = Arcanum.id(path + ".png");
		glow = json.get("glow").getAsBoolean() ? Arcanum.id(path + "_glow.png") : null;
		this.team = team ? Arcanum.id(path + "_team.png") : null;
		for (JsonElement e : json.getAsJsonArray("bones")) {
			JsonObject b = e.getAsJsonObject();
			String name = b.get("name").getAsString();
			String parent = b.get("parent").getAsString();
			ModelPart part = (parent.isEmpty() ? root : bones.get(parent)).getChild(name);
			bones.put(name, part);
			if (name.startsWith("form_")) {
				forms.put(part, Integer.parseInt(name.substring(5, name.indexOf('_', 5))));
			}
		}
	}

	static SummonModel load(String id, boolean team, Function<Identifier, RenderType> type) {
		try (var in = SummonModel.class.getResourceAsStream("/assets/arcanum/summon_models/" + id + ".json")) {
			if (in == null) {
				throw new IllegalStateException("fichier absent");
			}
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			MeshDefinition mesh = new MeshDefinition();
			Map<String, PartDefinition> parts = new HashMap<>();
			for (JsonElement e : json.getAsJsonArray("bones")) {
				JsonObject b = e.getAsJsonObject();
				CubeListBuilder cubes = CubeListBuilder.create();
				for (JsonElement c : b.getAsJsonArray("cubes")) {
					float[] v = floats(c.getAsJsonArray()); // u, v, x, y, z, largeur, hauteur, profondeur, gonflement
					cubes.texOffs((int) v[0], (int) v[1]).addBox(v[2], v[3], v[4], v[5], v[6], v[7], new CubeDeformation(v[8]));
				}
				float[] p = floats(b.getAsJsonArray("pivot"));
				float[] r = floats(b.getAsJsonArray("rotation"));
				String parent = b.get("parent").getAsString();
				String name = b.get("name").getAsString();
				parts.put(name, (parent.isEmpty() ? mesh.getRoot() : parts.get(parent)).addOrReplaceChild(name, cubes,
					PartPose.offsetAndRotation(p[0], p[1], p[2], (float) Math.toRadians(r[0]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[2]))));
			}
			int size = json.get("size").getAsInt();
			return new SummonModel(LayerDefinition.create(mesh, size, size).bakeRoot(), id, json, team, type);
		} catch (Exception e) {
			throw new IllegalStateException("Modèle d'invocation illisible : " + id, e);
		}
	}

	private static float[] floats(JsonArray a) {
		float[] out = new float[a.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = a.get(i).getAsFloat();
		}
		return out;
	}

	void turn(String bone, float x, float y, float z) {
		ModelPart p = bones.get(bone);
		if (p != null) {
			p.xRot += x;
			p.yRot += y;
			p.zRot += z;
		}
	}

	void move(String bone, float x, float y, float z) {
		ModelPart p = bones.get(bone);
		if (p != null) {
			p.x += x;
			p.y += y;
			p.z += z;
		}
	}

	boolean has(String bone) {
		return bones.containsKey(bone);
	}

	@Override
	public void setupAnim(SummonRenderState s) {
		super.setupAnim(s);
		forms.forEach((part, form) -> part.visible = form == s.form);
		if (bones.containsKey("lance")) {
			SummonAnimator.soldier(this, s);
		} else {
			SummonAnimator.whale(this, s);
		}
	}
}
