import bpy
import os
import sys
import json
import mathutils

def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)

def import_glb(filepath):
    if not os.path.exists(filepath):
        return []
    
    before_objs = set(bpy.context.scene.objects)
    bpy.ops.import_scene.gltf(filepath=filepath)
    after_objs = set(bpy.context.scene.objects)
    
    return list(after_objs - before_objs)

def count_polygons(objs):
    total = 0
    depsgraph = bpy.context.evaluated_depsgraph_get()
    for obj in objs:
        if obj.type == 'MESH':
            eval_obj = obj.evaluated_get(depsgraph)
            total += len(eval_obj.data.polygons)
    return total

def get_vertical_span(objs):
    min_z = float('inf')
    max_z = float('-inf')
    found = False
    for obj in objs:
        if obj.type == 'MESH':
            for v in obj.bound_box:
                # v is local coordinates, we need world coordinates, but assuming transforms applied, bound_box is world size relatively
                # Wait, bound_box is local, let's use global matrix multiplication
                global_v = obj.matrix_world @ mathutils.Vector((v[0], v[1], v[2]))
                if global_v.z < min_z: min_z = global_v.z
                if global_v.z > max_z: max_z = global_v.z
                found = True
    if found:
        return max_z - min_z
    return 0

def get_origin_drift(objs):
    max_drift = 0
    for obj in objs:
        if obj.type == 'MESH':
            drift = obj.location.length
            if drift > max_drift:
                max_drift = drift
    return max_drift

def main():
    output_dir = os.path.abspath('output/layers')
    report_path = os.path.abspath('output/validation/final_report.json')
    summary_path = os.path.abspath('output/validation/pipeline_summary.md')

    expected_files = {
        'skin.glb': {'target_faces': 30000},
        'skeleton.glb': {'target_faces': 40000},
        'muscles.glb': {'target_faces': 60000},
        'organs.glb': {'target_faces': 40000}, # combined organs might be larger
        'vessels.glb': {'target_faces': 50000}
    }

    report = {
        "files": {},
        "overall_status": "PASS"
    }

    for filename, req in expected_files.items():
        filepath = os.path.join(output_dir, filename)
        file_report = {"exists": False, "pass": False}
        
        if os.path.exists(filepath):
            file_report["exists"] = True
            clear_scene()
            imported_objs = import_glb(filepath)
            
            poly_count = count_polygons(imported_objs)
            height = get_vertical_span(imported_objs)
            drift = get_origin_drift(imported_objs)

            file_report["polygon_count"] = poly_count
            file_report["height"] = height
            file_report["origin_drift"] = drift
            
            # Allow 10% tolerance for poly count since decimate handles it
            poly_pass = poly_count <= (req['target_faces'] * 1.1)
            drift_pass = drift < 0.01
            # For heights, we check only skin height as it spans the full body
            height_pass = True
            if filename == 'skin.glb':
                height_pass = 1.2 <= height <= 2.5
                
            file_report["tests"] = {
                "poly_count_pass": poly_pass,
                "origin_drift_pass": drift_pass,
                "height_pass": height_pass
            }

            file_report["pass"] = poly_pass and drift_pass and height_pass
        else:
            file_report["error"] = "File not found"

        report["files"][filename] = file_report
        if not file_report["pass"]:
            report["overall_status"] = "FAIL"

    os.makedirs(os.path.dirname(report_path), exist_ok=True)
    with open(report_path, 'w') as f:
        json.dump(report, f, indent=4)

    # Generate Markdown Summary
    md_content = f"# Pipeline Validation Summary\n\n"
    md_content += f"**Overall Status:** {'✅ Ready for Meta Spatial SDK: YES' if report['overall_status'] == 'PASS' else '❌ FAILED'}\n\n"
    md_content += "## File Validation Details\n\n"
    for filename, details in report["files"].items():
        md_content += f"### {filename}\n"
        if details["exists"]:
            md_content += f"- **Polygons:** {details['polygon_count']} (Target: <= {expected_files[filename]['target_faces']})\n"
            md_content += f"- **Origin Drift:** {details['origin_drift']:.5f} meters\n"
            md_content += f"- **Height Span:** {details['height']:.2f} meters\n"
            md_content += f"- **Status:** {'✅ PASS' if details['pass'] else '❌ FAIL'}\n"
        else:
            md_content += f"- **Status:** ❌ File Missing\n"
        md_content += "\n"

    with open(summary_path, 'w') as f:
        f.write(md_content)
    
    print(f"Validation complete. Status: {report['overall_status']}")
    print(f"Report JSON saved to {report_path}")
    print(f"Summary MD saved to {summary_path}")

if __name__ == "__main__":
    main()
