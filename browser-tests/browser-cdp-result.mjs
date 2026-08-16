/* Wait for a browser regression page to publish PASS/FAIL through its body. */

const port = process.argv[2] || "9334";
const urlNeedle = process.argv[3] || "browser-test.html";

let targets;
for (let attempt = 0; attempt < 100; attempt++) {
  try {
    targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    if (targets.some((item) => item.type === "page" && item.url.includes(urlNeedle)))
      break;
  } catch (_) {
    // The debugging endpoint is still starting.
  }
  await new Promise((resolve) => setTimeout(resolve, 100));
}

const target = targets && targets.find((item) =>
  item.type === "page" && item.url.includes(urlNeedle));
if (!target)
  throw new Error(`browser test page was not found on debugging port ${port}`);

const socket = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  socket.addEventListener("open", resolve, { once: true });
  socket.addEventListener("error", reject, { once: true });
});

// The target can become visible through CDP just before its initial navigation
// replaces the execution context.  Let that navigation settle before probing.
await new Promise((resolve) => setTimeout(resolve, 750));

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

const evaluation = await send("Runtime.evaluate", {
  expression: `new Promise((resolve, reject) => {
    const started = performance.now();
    const check = () => {
      const status = document.body && document.body.dataset.result;
      if (status === 'PASS' || status === 'FAIL') {
        resolve({ status, details: document.getElementById('result').textContent });
        return;
      }
      if (performance.now() - started > 20000) {
        reject(new Error('browser regression result timed out'));
        return;
      }
      setTimeout(check, 50);
    };
    check();
  })`,
  awaitPromise: true,
  returnByValue: true,
});

if (evaluation.exceptionDetails)
  throw new Error(evaluation.exceptionDetails.text);

const value = evaluation.result.value;
console.log(value.details);
if (value.status !== "PASS") {
  const diagnostic = await send("Runtime.evaluate", {
    expression: `(() => {
      const sim = document.getElementById('simulator').contentWindow.CircuitJS1;
      return {
        time: sim.getTime(),
        running: sim.isRunning(),
        elements: sim.getElements().map((element) => ({
          type: element.getType(),
          info: element.getInfo(),
          voltages: Array.from({ length: element.getPostCount() }, (_, index) =>
            element.getVoltage(index))
        }))
      };
    })()`,
    returnByValue: true,
  });
  console.log(JSON.stringify(diagnostic.result.value, null, 2));
  socket.close();
  throw new Error(value.details);
}
socket.close();
