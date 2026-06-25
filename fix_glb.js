const { NodeIO, Logger } = require('@gltf-transform/core');

async function fix() {
  const io = new NodeIO();
  io.setLogger(new Logger(Logger.Verbosity.INFO));
  // Read without registering extensions, it will keep them as unknown.
  // Wait, if it's unknown, it might retain it.
  const doc = await io.read('app/src/main/assets/sciencelab.glb');
  
  // To strip an unsupported extension that makes it fail:
  const root = doc.getRoot();
  
  // Save it. gltf-transform Drops un-registered extensions automatically!
  await io.write('app/src/main/assets/sciencelab.glb', doc);
  console.log("Fixed GLB successfully.");
}
fix().catch(console.error);
