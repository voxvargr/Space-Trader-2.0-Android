extends SceneTree

# Yaw and elevation of the orthographic inventory camera, in degrees.
const ANGLES = {
	"water": [-30, 29], "furs": [38, 34], "food": [45, 24], "ore": [25, 33],
	"games": [120, 20], "firearms": [14, 22], "medicine": [24, 41],
	"machines": [44, 28], "narcotics": [28, 24], "robots": [40, 23]
}

func _initialize() -> void:
	bake.call_deferred()

func bake() -> void:
	var paths: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://scenes.json"))
	var output := OS.get_cmdline_user_args()[0]
	for key in paths:
		var scene := load(paths[key]) as PackedScene
		if not scene:
			push_error(paths[key])
			quit(1)
			return
		var viewport := SubViewport.new()
		viewport.own_world_3d = true
		viewport.render_target_update_mode = SubViewport.UPDATE_ALWAYS
		viewport.msaa_3d = Viewport.MSAA_4X
		root.add_child(viewport)
		var model := scene.instantiate() as Node3D
		viewport.add_child(model)
		var port: bool = key == "port" or key == "yard"
		var folder := output.path_join("drawable-nodpi" if port else "drawable-xxxhdpi")
		if port:
			viewport.size = Vector2i(2304, 720)
			var camera := model.get_node("Cover Camera") as Camera3D
			camera.keep_aspect = Camera3D.KEEP_WIDTH
			if key == "yard":
				camera.position = Vector3(-17, 22, 6)
				camera.look_at(Vector3(8, 5, -15))
				camera.fov = 73.0
			else:
				camera.position = Vector3(16, 7, 30)
				camera.look_at(Vector3(3, 3.0, 1))
				camera.fov = 67.0
			camera.make_current()
		else:
			viewport.size = Vector2i(512, 512)
			viewport.transparent_bg = true
			light_and_frame(viewport, model, ANGLES[key])
		for i in 4:
			await RenderingServer.frame_post_draw
		var result := viewport.get_texture().get_image()
		if result.is_empty() or result.get_used_rect().size.x < 20:
			push_error("Empty render for " + key)
			quit(1)
			return
		result.resize(1152 if port else 128, 360 if port else 128, Image.INTERPOLATE_LANCZOS)
		var file := folder.path_join("st2_" + key + ".webp")
		DirAccess.make_dir_recursive_absolute(folder)
		if result.save_webp(file, port, 0.93) != OK:
			push_error("Failed to save " + file)
			quit(1)
			return
		print("Saved ", file)
		viewport.free()
	quit()

func light_and_frame(viewport: SubViewport, model: Node3D, angle: Array) -> void:
	var env := Environment.new()
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color("dce6ff")
	env.ambient_light_energy = 1.25
	var camera := Camera3D.new()
	camera.environment = env
	camera.projection = Camera3D.PROJECTION_ORTHOGONAL
	viewport.add_child(camera)
	camera.rotation_degrees = Vector3(-angle[1], angle[0], 0)
	var bounds := AABB()
	var first := true
	for mesh in model.find_children("*", "MeshInstance3D", true, false):
		if mesh.mesh == null or not mesh.is_visible_in_tree():
			continue
		var to_view: Transform3D = camera.transform.affine_inverse() * mesh.global_transform
		for point in mesh.mesh.get_faces():
			var local: Vector3 = to_view * point
			bounds = AABB(local, Vector3.ZERO) if first else bounds.expand(local)
			first = false
	camera.size = maxf(bounds.size.x, bounds.size.y) * 1.1
	camera.position = camera.basis * (bounds.get_center() + Vector3.BACK * (bounds.size.z + camera.size))
	camera.near = camera.size * 0.01
	camera.far = 3.0 * (bounds.size.z + camera.size)
	for setup in [[Vector3(-43, 38, 0), Color("fff3d8"), 2.1],
				  [Vector3(-15, 155, 0), Color("89caff"), 2.4]]:
		var light := DirectionalLight3D.new()
		camera.add_child(light)
		light.rotation_degrees = setup[0]
		light.light_color = setup[1]
		light.light_energy = setup[2]
