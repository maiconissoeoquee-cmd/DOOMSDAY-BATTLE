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
        require(by_name[name] in scene_roots, name + " not linked to default scene")

    skins = doc.get("skins", [])
    require(len(skins) >= 2, "expected two character skins")
    for skin in skins:
        joints = skin.get("joints", [])
        require(bool(joints), "skin has no joints")
        require(all(0 <= joint < len(nodes) for joint in joints), "skin has invalid joint")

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

    meshes = doc.get("meshes", [])
    materials = doc.get("materials", [])
    require(bool(meshes), "no meshes")
    for mesh in meshes:
        for primitive in mesh.get("primitives", []):
            for accessor in primitive.get("attributes", {}).values():
                require(0 <= accessor < len(accessors),
                        "bad vertex accessor in " + str(mesh.get("name")))
            if "indices" in primitive:
                require(0 <= primitive["indices"] < len(accessors),
                        "bad index accessor in " + str(mesh.get("name")))
            if "material" in primitive:
                require(0 <= primitive["material"] < len(materials),
                        "bad material index in " + str(mesh.get("name")))

    print("GLB valid:", len(nodes), "nodes,", len(meshes), "meshes,",
          len(skins), "skins,", len(animations), "animations, two arenas,",
          "and 28 named combat clips.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: validate_fight_scene.py path/to/scene.glb")
    main(sys.argv[1])
