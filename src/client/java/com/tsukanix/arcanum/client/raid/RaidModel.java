package com.tsukanix.arcanum.client.raid;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.Arcanum;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

/**
 * Modèle d'une créature de raid, lu dans {@code assets/arcanum/raid_models/<nom>.json}. Le fichier et sa texture sont
 * fabriqués par {@code tools/raid/modeles.py}. Un os « form_2_… » n'est visible que si la créature tient l'arme 2.
 */
public final class RaidModel extends EntityModel<RaidRenderState> {
	private static final Map<String, RaidModel> ALL = new HashMap<>();

	public final Identifier texture;
	/** Ce qui brille dans le noir, ou null. */
	public final @Nullable Identifier glow;
	private final Map<String, ModelPart> bones = new HashMap<>();
	/** L'os qui porte chaque os ; vide pour ceux du premier rang. */
	private final Map<String, String> parents = new HashMap<>();
	private final Map<ModelPart, Integer> forms = new HashMap<>();
	private final String rig;

	private RaidModel(ModelPart root, String id, JsonObject json) {
		super(root);
		texture = Arcanum.id("textures/entity/raid/" + id + ".png");
		glow = json.get("glow").getAsBoolean() ? Arcanum.id("textures/entity/raid/" + id + "_glow.png") : null;
		rig = json.get("rig").getAsString();
		for (JsonElement e : json.getAsJsonArray("bones")) {
			JsonObject b = e.getAsJsonObject();
			String name = b.get("name").getAsString();
			String parent = b.get("parent").getAsString();
			ModelPart part = (parent.isEmpty() ? root : bones.get(parent)).getChild(name);
			bones.put(name, part);
			parents.put(name, parent);
			if (name.startsWith("form_")) {
				forms.put(part, Integer.parseInt(name.substring(5, name.indexOf('_', 5))));
			}
		}
	}

	/** Le modèle de ce nom, chargé une seule fois. */
	public static RaidModel get(String id) {
		return ALL.computeIfAbsent(id, RaidModel::load);
	}

	private static RaidModel load(String id) {
		try (var in = RaidModel.class.getResourceAsStream("/assets/arcanum/raid_models/" + id + ".json")) {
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
				parts.put(b.get("name").getAsString(), (parent.isEmpty() ? mesh.getRoot() : parts.get(parent)).addOrReplaceChild(b.get("name").getAsString(), cubes,
					PartPose.offsetAndRotation(p[0], p[1], p[2], (float) Math.toRadians(r[0]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[2]))));
			}
			int size = json.get("size").getAsInt();
			return new RaidModel(LayerDefinition.create(mesh, size, size).bakeRoot(), id, json);
		} catch (Exception e) {
			Arcanum.LOGGER.error("Modèle de raid illisible : {}", id, e);
			if (id.equals("statue")) {
				throw new IllegalStateException(e);
			}
			return get("statue"); // mieux vaut une statue qu'un jeu fermé
		}
	}

	private static float[] floats(JsonArray a) {
		float[] out = new float[a.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = a.get(i).getAsFloat();
		}
		return out;
	}

	/** Un os, ou null si ce modèle ne l'a pas. */
	public @Nullable ModelPart bone(String name) {
		return bones.get(name);
	}

	/** Place le dessin à ce point du corps, donné au repos ({@code WeakPoint}) : il suit l'os dans tous ses gestes. */
	void attach(PoseStack pose, String bone, float x, float y, float z) {
		Vector3f rest = new Vector3f();
		root().translateAndRotate(pose);
		follow(pose, bone, rest);
		pose.translate((x - rest.x) / 16, (y - rest.y) / 16, (z - rest.z) / 16);
	}

	private void follow(PoseStack pose, String bone, Vector3f rest) {
		ModelPart part = bones.get(bone);
		if (part == null) {
			return;
		}
		follow(pose, parents.get(bone), rest);
		part.translateAndRotate(pose);
		PartPose at = part.getInitialPose();
		rest.add(at.x(), at.y(), at.z());
	}

	@Override
	public void setupAnim(RaidRenderState s) {
		super.setupAnim(s);
		forms.forEach((part, form) -> part.visible = form == s.form);
		RaidAnimator.animate(rig, this, s);
	}
}
