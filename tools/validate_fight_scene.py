#!/usr/bin/env python3
"""Validate the combined DOOMSDAY-BATTLE GLB before Android builds."""
import json
import struct
import sys
from pathlib import Path

ACTIONS = ("Idle", "Walk", "Run", "Jab", "Cross", "Heavy", "Kick",
           "Block", "Hit", "Special", "Victory", "Ko", "Jump", "Dodge")
NODES = ("Fight_Deadpool_Root", "Fight_DoctorDoom_Root",
         "Fight_Arena_Root", "Fight_Arena_Ruins_Root")


def require(condition, message):
    if not condition:
        raise SystemExit("GLB validation failed: " + message)


def main(path):
    data = Path(path).read_bytes()
    require(len(data) >= 20, "file too short")
    magic, version, total = struct.unpack_from("<4sII", data, 0)
    require(magic == b"glTF" and version == 2, "not a GLB 2.0 file")
    require(total == len(data), "header length mismatch")
    offset = 12
    json_chunk = bin_chunk = None
    while offset < total:
        require(offset + 8 <= total, "truncated chunk header")
        length, kind = struct.unpack_from("<II", data, offset)
        offset += 8
        end = offset + length
        require(end <= total, "chunk extends beyond file")
        chunk = data[offset:end]
        offset = end
        if kind == 0x4E4F534A:
            require(json_chunk is None, "duplicate JSON chunk")
            json_chunk = chunk
        elif kind == 0x004E4942:
            require(bin_chunk is None, "duplicate BIN chunk")
            bin_chunk = chunk
    require(json_chunk is not None and bin_chunk is not None, "missing JSON or BIN chunk")
    doc = json.loads(json_chunk.decode("utf-8").rstrip(" \t\r\n\0"))
    require(doc.get("asset", {}).get("version") == "2.0", "asset.version is not 2.0")
    buffers = doc.get("buffers", [])
    require(bool(buffers) and buffers[0].get("byteLength", 0) <= len(bin_chunk),
            "binary chunk shorter than declared buffer")

    nodes = doc.get("nodes", [])
    by_name = {node.get("name"): i for i, node in enumerate(nodes) if node.get("name")}
    for name in NODES:
        require(name in by_name, "missing node " + name)
    scene_index = doc.get("scene", 0)
    scenes = doc.get("scenes", [])
    require(0 <= scene_index < len(scenes), "default scene index invalid")
    scene_roots = set(scenes[scene_index].get("nodes", []))
    default_scene_nodes = set()
    pending_scene_nodes = list(scene_roots)
    while pending_scene_nodes:
        current = pending_scene_nodes.pop()
        if current in default_scene_nodes:
            continue
        require(0 <= current < len(nodes), "default scene contains an invalid node")
        default_scene_nodes.add(current)
        pending_scene_nodes.extend(nodes[current].get("children", []))
    for name in ("Fight_Deadpool_Root", "Fight_DoctorDoom_Root"):
        require(by_name[name] in default_scene_nodes,
                name + " is not reachable from the default glTF scene")
    for name in ("Fight_Arena_Root", "Fight_Arena_Ruins_Root"):
        root_index = by_name[name]
        require(root_index in scene_roots, name + " not linked to default scene")
        mesh_index = nodes[root_index].get("mesh", -1)
        require(0 <= mesh_index < len(doc.get("meshes", [])),
                name + " is not a valid arena mesh root")

    def subtree(root_index):
        visited = set()
        pending = [root_index]
        while pending:
            index = pending.pop()
            if index in visited:
                continue
            visited.add(index)
            pending.extend(nodes[index].get("children", []))
        return visited

    fighter_subtrees = {
        "Deadpool": subtree(by_name["Fight_Deadpool_Root"]),
        "DoctorDoom": subtree(by_name["Fight_DoctorDoom_Root"]),
    }

    skins = doc.get("skins", [])
    require(len(skins) == 2, "expected exactly two character skins")
    skin_owners = []
    for skin in skins:
        joints = set(skin.get("joints", []))
        require(bool(joints), "skin has no joints")
        require(all(0 <= joint < len(nodes) for joint in joints), "skin has invalid joint")
        matches = [owner for owner, hierarchy in fighter_subtrees.items()
                   if joints.issubset(hierarchy)]
        require(len(matches) == 1,
                "skin joints must belong to exactly one fighter hierarchy")
        skin_owners.append(matches[0])
    require(set(skin_owners) == {"Deadpool", "DoctorDoom"},
            "the two skins do not map one-to-one to the two fighters")

    skin_owner_by_index = {index: owner for index, owner in enumerate(skin_owners)}
    fighter_joint_sets = {
        "Deadpool": set(skins[skin_owners.index("Deadpool")].get("joints", [])),
        "DoctorDoom": set(skins[skin_owners.index("DoctorDoom")].get("joints", [])),
    }
    for owner, hierarchy in fighter_subtrees.items():
        skinned_mesh_nodes = [
            index for index in hierarchy
            if nodes[index].get("mesh") is not None and nodes[index].get("skin") is not None
        ]
        require(bool(skinned_mesh_nodes), owner + " has no skinned mesh node in its scene hierarchy")
        for index in skinned_mesh_nodes:
            skin_index = nodes[index]["skin"]
            require(0 <= skin_index < len(skins), owner + " mesh has an invalid skin index")
            require(skin_owner_by_index.get(skin_index) == owner,
                    owner + " mesh is bound to the other fighter's skin")

    accessors = doc.get("accessors", [])
    buffer_views = doc.get("bufferViews", [])
    animations = doc.get("animations", [])

    component_formats = {
        5120: ("b", 1), 5121: ("B", 1), 5122: ("h", 2),
        5123: ("H", 2), 5125: ("I", 4), 5126: ("f", 4),
    }
    type_widths = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4,
                   "MAT2": 4, "MAT3": 9, "MAT4": 16}

    def accessor_numbers(index):
        accessor = accessors[index]
        fmt = component_formats.get(accessor.get("componentType"))
        view_index = accessor.get("bufferView")
        if fmt is None or view_index is None or accessor.get("sparse"):
            return []
        view = buffer_views[view_index]
        code, component_size = fmt
        width = type_widths[accessor["type"]]
        packed_size = component_size * width
        stride = view.get("byteStride", packed_size)
        start = view.get("byteOffset", 0) + accessor.get("byteOffset", 0)
        values = []
        for item in range(accessor.get("count", 0)):
            offset = start + item * stride
            values.extend(struct.unpack_from("<" + str(width) + code, bin_chunk, offset))
        return values
    names = {item.get("name"): item for item in animations}
    for prefix in ("Deadpool", "DoctorDoom"):
        for action in ACTIONS:
            name = prefix + "_" + action
            anim = names.get(name)
            require(anim is not None, "missing animation " + name)
            require(bool(anim.get("channels")) and bool(anim.get("samplers")),
                    "empty animation " + name)
            for sampler in anim["samplers"]:
                require(0 <= sampler.get("input", -1) < len(accessors),
                        "bad input accessor in " + name)
                require(0 <= sampler.get("output", -1) < len(accessors),
                        "bad output accessor in " + name)
            targeted_joints = set()
            has_varying_track = False
            for sampler in anim["samplers"]:
                input_index = sampler.get("input", -1)
                output_index = sampler.get("output", -1)
                require(0 <= input_index < len(accessors),
                        "bad input accessor in " + name)
                require(0 <= output_index < len(accessors),
                        "bad output accessor in " + name)
                times = accessor_numbers(input_index)
                require(len(times) >= 2 and max(times) - min(times) > 1e-5,
                        "animation " + name + " has no advancing timeline")
                values = accessor_numbers(output_index)
                if values and max(values) - min(values) > 1e-5:
                    has_varying_track = True
            root_index = by_name["Fight_Deadpool_Root" if prefix == "Deadpool"
                                 else "Fight_DoctorDoom_Root"]
            for channel in anim["channels"]:
                target = channel.get("target", {}).get("node", -1)
                require(0 <= target < len(nodes), "bad target node in " + name)
                require(target in fighter_subtrees[prefix],
                        "animation " + name + " targets a node outside " + prefix)
                require(target != root_index,
                        "animation " + name + " overrides the runtime-controlled fighter root")
                if target in fighter_joint_sets[prefix]:
                    targeted_joints.add(target)
            require(bool(targeted_joints),
                    "animation " + name + " does not animate any joint in " + prefix)
            require(has_varying_track,
                    "animation " + name + " has no changing keyframe values")

    meshes = doc.get("meshes", [])
    materials = doc.get("materials", [])
    require(bool(meshes), "no meshes")
    skinned_primitive_count = 0
    for mesh in meshes:
        for primitive in mesh.get("primitives", []):
            attributes = primitive.get("attributes", {})
            has_joints = "JOINTS_0" in attributes
            has_weights = "WEIGHTS_0" in attributes
            require(has_joints == has_weights,
                    "mesh " + str(mesh.get("name")) + " has incomplete skinning attributes")
            if has_joints:
                skinned_primitive_count += 1
            for accessor in attributes.values():
                require(0 <= accessor < len(accessors),
                        "bad vertex accessor in " + str(mesh.get("name")))
            if "indices" in primitive:
                require(0 <= primitive["indices"] < len(accessors),
                        "bad index accessor in " + str(mesh.get("name")))
            if "material" in primitive:
                require(0 <= primitive["material"] < len(materials),
                        "bad material index in " + str(mesh.get("name")))
    require(skinned_primitive_count >= 2,
            "expected skinned character mesh primitives with JOINTS_0 and WEIGHTS_0")

    print("GLB valid:", len(nodes), "nodes,", len(meshes), "meshes,",
          len(skins), "correctly owned skins,", len(animations), "animations,",
          skinned_primitive_count, "skinned primitives, two arenas,",
          "and 28 correctly targeted combat clips.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: validate_fight_scene.py path/to/scene.glb")
    main(sys.argv[1])
