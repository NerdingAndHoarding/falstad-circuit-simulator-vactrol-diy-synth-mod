/* Smoke-test a running CircuitJS Electron desktop app through Chromium CDP. */

const port = process.argv[2] || "9333";
let targets;
for (let attempt = 0; attempt < 100; attempt++) {
  try {
    targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    if (targets.some((item) => item.type === "page" && item.url.includes("circuitjs.html"))) break;
  } catch (_) {}
  await new Promise((resolve) => setTimeout(resolve, 100));
}
if (!targets) throw new Error("CircuitJS desktop debugging endpoint did not start");
const target = targets.find((item) => item.type === "page" && item.url.includes("circuitjs.html"));
if (!target)
  throw new Error("CircuitJS desktop page was not found");

const socket = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  socket.addEventListener("open", resolve, { once: true });
  socket.addEventListener("error", reject, { once: true });
});

let nextId = 1;
function send(method, params = {}) {
  const id = nextId++;
  socket.send(JSON.stringify({ id, method, params }));
  return new Promise((resolve, reject) => {
    function receive(event) {
      const message = JSON.parse(event.data);
      if (message.id !== id)
        return;
      socket.removeEventListener("message", receive);
      if (message.error)
        reject(new Error(JSON.stringify(message.error)));
      else
        resolve(message.result);
    }
    socket.addEventListener("message", receive);
  });
}

const probe = await send("Runtime.evaluate", {
  expression: `new Promise((resolve, reject) => {
    const started = performance.now();
    const check = () => {
      const value = {
        title: document.title,
        url: location.href,
        apiType: typeof CircuitJS1,
        loaded: document.querySelectorAll('canvas').length > 0
      };
      if (value.loaded && value.url.startsWith('file:') && value.apiType === 'object') {
        resolve(value);
        return;
      }
      if (performance.now() - started > 20000) {
        reject(new Error('desktop page did not finish loading: ' + JSON.stringify(value)));
        return;
      }
      setTimeout(check, 100);
    };
    check();
  })`,
  awaitPromise: true,
  returnByValue: true,
});

if (probe.exceptionDetails)
  throw new Error(probe.exceptionDetails.text);

const value = probe.result.value;
if (!value.loaded || !value.url.startsWith("file:") || value.apiType !== "object")
  throw new Error(`desktop probe failed: ${JSON.stringify(value)}`);

// CircuitJS may still be completing its asynchronous default-circuit import
// after the canvas and public API appear.  Let that one-time import finish.
await new Promise((resolve) => setTimeout(resolve, 1200));

const componentProbe = await send("Runtime.evaluate", {
  expression: `new Promise((resolve, reject) => {
    const circuit = [
      '$ 1 0.00005 1 50 5 50 5e-11',
      '418 200 128 200 96 0 1 40 5 0 0 0.5 drive',
      'r 200 128 320 128 0 82',
      'g 320 192 320 208 0 0',
      '391 320 160 432 160 0 10000000 30000 0.8 1500 0.0025 0.008403422185645153 1e-7',
      '418 560 128 560 96 0 1 40 5 0 0 0.5 sense',
      'r 560 128 432 128 0 10000',
      'g 432 192 432 208 0 0'
    ].join('\\n');
    CircuitJS1.importCircuit(circuit, false);
    CircuitJS1.setMaxTimeStep(50e-6);
    CircuitJS1.setExtVoltage('drive', 5);
    CircuitJS1.setExtVoltage('sense', 5);
    const vactrol = CircuitJS1.getElements().find((element) =>
      element.getType() === 'VactrolElm');
    const timeout = setTimeout(() => reject(new Error('desktop simulation timed out')), 5000);
    CircuitJS1.ontimestep = () => {
      if (CircuitJS1.getTime() < .025)
        return;
      CircuitJS1.setSimRunning(false);
      clearTimeout(timeout);
      const voltage = vactrol.getVoltage(2) - vactrol.getVoltage(3);
      resolve({
        type: vactrol && vactrol.getType(),
        posts: vactrol && vactrol.getPostCount(),
        exportPreserved: /(?:<Vactrol |^391 )/m.test(CircuitJS1.exportCircuit()),
        onResistance: Math.abs(voltage / vactrol.getCurrent()),
        outputVoltage: voltage
      });
    };
    CircuitJS1.setSimRunning(true);
  })`,
  awaitPromise: true,
  returnByValue: true,
});

if (componentProbe.exceptionDetails)
  throw new Error(componentProbe.exceptionDetails.text);
const component = componentProbe.result.value;
if (component.type !== "VactrolElm" || component.posts !== 4 || !component.exportPreserved ||
    !(component.onResistance > 1400 && component.onResistance < 1800) ||
    !(component.outputVoltage > .55 && component.outputVoltage < .80))
  throw new Error(`desktop component probe failed: ${JSON.stringify(component)}`);

const audioProbe = await send("Runtime.evaluate", {
  expression: `(() => {
    const circuit = [
      '$ 1 0.00005 1 50 5 50 5e-11',
      '211 320 160 432 160 0 60 8000 1'
    ].join('\\n');
    CircuitJS1.importCircuit(circuit, false);
    const audio = CircuitJS1.getElements().find((element) =>
      element.getType() === 'AudioOutputElm');
    const audioBuffer = audio && audio.getInfo()[4];
    const exported = CircuitJS1.exportCircuit();
    CircuitJS1.importCircuit(exported.replace(/\\sdu="[^"]*"/, ''), false);
    const defaultAudio = CircuitJS1.getElements().find((element) =>
      element.getType() === 'AudioOutputElm');
    return {
      audioType: audio && audio.getType(),
      audioBuffer,
      audioDefaultBuffer: defaultAudio && defaultAudio.getInfo()[4]
    };
  })()`,
  returnByValue: true,
});

if (audioProbe.exceptionDetails)
  throw new Error(audioProbe.exceptionDetails.text);
const audio = audioProbe.result.value;
if (audio.audioType !== "AudioOutputElm" || !audio.audioBuffer.includes("0/480000") ||
    !audio.audioDefaultBuffer.includes("0/480000"))
  throw new Error(`desktop audio probe failed: ${JSON.stringify(audio)}`);

console.log("CircuitJS desktop smoke test passed");
console.log(JSON.stringify({ ...value, ...component, ...audio }, null, 2));
socket.close();
