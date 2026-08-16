/* Verify that the public landing page runs all four supplied simulators. */

const port = process.argv[2] || "9340";
let targets;
for (let attempt = 0; attempt < 200; attempt++) {
  try {
    targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    if (targets.some((item) => item.type === "page" && /\/index\.html/.test(item.url))) break;
  } catch (_) {}
  await new Promise((resolve) => setTimeout(resolve, 100));
}

const target = targets && targets.find((item) => item.type === "page" && /\/index\.html/.test(item.url));
if (!target) throw new Error("showcase page was not found");

const socket = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  socket.addEventListener("open", resolve, { once: true });
  socket.addEventListener("error", reject, { once: true });
});
await new Promise((resolve) => setTimeout(resolve, 750));

let nextId = 1;
function send(method, params = {}) {
  const id = nextId++;
  socket.send(JSON.stringify({ id, method, params }));
  return new Promise((resolve, reject) => {
    function receive(event) {
      const message = JSON.parse(event.data);
      if (message.id !== id) return;
      socket.removeEventListener("message", receive);
      if (message.error) reject(new Error(JSON.stringify(message.error)));
      else resolve(message.result);
    }
    socket.addEventListener("message", receive);
  });
}

const evaluation = await send("Runtime.evaluate", {
  expression: `new Promise((resolve, reject) => {
    const started = performance.now();
    const check = () => {
      const frames = Array.from(document.querySelectorAll('iframe'));
      if (frames.length === 4 && frames.every((frame) =>
          frame.contentWindow && frame.contentWindow.CircuitJS1 &&
          frame.contentWindow.CircuitJS1.getElements().length > 0)) {
        resolve(frames.map((frame) => ({
          title: frame.title,
          url: frame.contentWindow.location.href,
          types: frame.contentWindow.CircuitJS1.getElements().map((element) => element.getType())
        })));
        return;
      }
      if (performance.now() - started > 45000) {
        reject(new Error('four-simulator showcase timed out'));
        return;
      }
      setTimeout(check, 100);
    };
    check();
  })`,
  awaitPromise: true,
  returnByValue: true
});

if (evaluation.exceptionDetails) throw new Error(evaluation.exceptionDetails.text);
const frames = evaluation.result.value;
const requiredTypes = [
  ["NTransistorElm", "AudioOutputElm"],
  ["NTransistorElm"],
  ["VactrolElm", "AudioOutputElm"],
  ["VactrolElm", "AudioOutputElm"]
];
for (let i = 0; i < requiredTypes.length; i++) {
  for (const type of requiredTypes[i]) {
    if (!frames[i].types.includes(type)) {
      throw new Error(`frame ${i + 1} is missing ${type}: ${JSON.stringify(frames[i])}`);
    }
  }
}

console.log("Four-simulator showcase test passed");
console.log(JSON.stringify(frames, null, 2));
socket.close();
