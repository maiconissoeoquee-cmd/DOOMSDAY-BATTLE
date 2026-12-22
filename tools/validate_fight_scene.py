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

    accessors = doc.get("accessors", [])
    animations = doc.get("animations", [])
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
            for channel in anim["channels"]:
                target = channel.get("target", {}).get("node", -1)
                require(0 <= target < len(nodes), "bad target node in " + name)
                require(target in fighter_subtrees[prefix],
                        "animation " + name + " targets a node outside " + prefix)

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
