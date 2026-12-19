/*
 * Desktop wrapper modifications Copyright (C) 2026 Nerding and Hoarding.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

'use strict';

const { app, BrowserWindow, Menu, dialog, ipcMain } = require('electron');
const fs = require('fs');
const path = require('path');
const { pathToFileURL } = require('url');

const windows = [];
const startupCircuits = new Map();
let pendingOpenFile = null;
let argvConsumed = false;

function getFileFromArgv(argv) {
  for (let i = 1; i < argv.length; i++) {
    if (!argv[i].startsWith('-')) return argv[i];
  }
  return null;
}

function getParamsFromArgv(argv) {
  const params = {};
  const allowed = new Set([
    'startCircuit', 'startLabel', 'startCircuitLink', 'positiveColor',
    'negativeColor', 'neutralColor', 'selectColor', 'currentColor',
    'mouseMode', 'running'
  ]);
  for (let i = 1; i < argv.length; i++) {
    const arg = argv[i];
    if (!arg.startsWith('--')) continue;
    const eq = arg.indexOf('=');
    let key;
    let value;
    if (eq >= 0) {
      key = arg.substring(2, eq);
      value = arg.substring(eq + 1);
    } else if (i + 1 < argv.length && !argv[i + 1].startsWith('-')) {
      key = arg.substring(2);
      value = argv[++i];
    } else {
      key = arg.substring(2);
      value = 'true';
    }
    if (allowed.has(key)) params[key] = value;
  }
  return params;
}

const extraParams = getParamsFromArgv(process.argv);

if (process.argv.includes('--help')) {
  console.log([
    'Usage: CircuitJS1 [options] [file.cir]',
    '',
    'Options:',
    '  --help                   Show this help message',
    '  --startCircuit=URL       Load a bundled circuit',
    '  --startLabel=LABEL       Label for the circuit',
    '  --startCircuitLink=URL   Load a circuit link',
    '  --running=false          Start with simulation paused',
    '  --mouseMode=MODE         Initial mouse mode'
  ].join('\n'));
  app.exit(0);
}

function trustedWindow(event) {
  const win = BrowserWindow.fromWebContents(event.sender);
  if (!win || !windows.includes(win)) throw new Error('Untrusted IPC sender');
  return win;
}

ipcMain.on('get-start-circuit', (event) => {
  trustedWindow(event);
  event.returnValue = startupCircuits.get(event.sender.id) || null;
});

ipcMain.handle('show-save-dialog', async (event, defaultPath) => {
  const win = trustedWindow(event);
  const options = {};
  if (typeof defaultPath === 'string' && defaultPath.length) {
    options.defaultPath = path.basename(defaultPath);
  }
  return dialog.showSaveDialog(win, options);
});

ipcMain.handle('save-file', async (event, filePath, data, encoding) => {
  trustedWindow(event);
  if (typeof filePath !== 'string' || !filePath.length) {
    throw new Error('No output file selected');
  }
  const allowedEncoding = encoding === 'base64' ? 'base64' : 'utf8';
  await fs.promises.writeFile(filePath, data, { encoding: allowedEncoding });
  return true;
});

ipcMain.handle('open-file', async (event) => {
  const win = trustedWindow(event);
  const result = await dialog.showOpenDialog(win, { properties: ['openFile'] });
  if (result.canceled || !result.filePaths.length) return null;
  const filePath = result.filePaths[0];
  return {
    text: await fs.promises.readFile(filePath, 'utf8'),
    name: path.basename(filePath),
    filePath
  };
});

ipcMain.on('toggle-dev-tools', (event) => trustedWindow(event).webContents.toggleDevTools());
ipcMain.on('new-window', (event) => {
  trustedWindow(event);
  createWindow();
});

function readStartupCircuit(filePath) {
  if (!filePath) return null;
  try {
    return {
      text: fs.readFileSync(filePath, 'utf8'),
      name: path.basename(filePath),
      filePath
    };
  } catch (error) {
    dialog.showErrorBox('Unable to open circuit', error.message);
    return null;
  }
}

function createWindow() {
  let fileToOpen = pendingOpenFile;
  pendingOpenFile = null;
  if (!fileToOpen && !argvConsumed && process.platform !== 'darwin') {
    fileToOpen = getFileFromArgv(process.argv);
    argvConsumed = true;
  }

  const mainWindow = new BrowserWindow({
    width: 1100,
    height: 760,
    minWidth: 800,
    minHeight: 600,
    title: 'Falstad Circuit Simulator Vactrol DIY synth mod',
    webPreferences: {
      contextIsolation: true,
      sandbox: true,
      nodeIntegration: false,
      webSecurity: true,
      preload: path.join(__dirname, 'preload.js')
    }
  });

  // webContents is already destroyed when 'closed' fires, so keep the id now
  const webContentsId = mainWindow.webContents.id;
  windows.push(mainWindow);
  startupCircuits.set(webContentsId, readStartupCircuit(fileToOpen));

  const query = new URLSearchParams(extraParams);
  let loadUrl = pathToFileURL(path.join(__dirname, 'war', 'circuitjs.html')).toString();
  if (query.toString()) loadUrl += '?' + query.toString();
  mainWindow.loadURL(loadUrl);

  mainWindow.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  mainWindow.webContents.on('will-navigate', (event, destination) => {
    const allowedRoot = pathToFileURL(path.join(__dirname, 'war') + path.sep).toString();
    if (!destination.startsWith(allowedRoot)) event.preventDefault();
  });

  mainWindow.on('closed', () => {
    startupCircuits.delete(webContentsId);
    const index = windows.indexOf(mainWindow);
    if (index >= 0) windows.splice(index, 1);
  });
}

const menuTemplate = [{
  label: 'Edit',
  submenu: [
    { role: 'undo' }, { role: 'redo' }, { type: 'separator' },
    { role: 'cut' }, { role: 'copy' }, { role: 'paste' }, { role: 'selectAll' }
  ]
}];

if (process.platform === 'darwin') {
  menuTemplate.unshift({
    label: app.name,
    submenu: [{ role: 'about' }, { type: 'separator' }, { role: 'hide' },
      { role: 'hideOthers' }, { role: 'unhide' }, { type: 'separator' }, { role: 'quit' }]
  });
  Menu.setApplicationMenu(Menu.buildFromTemplate(menuTemplate));
} else {
  Menu.setApplicationMenu(null);
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', (event, argv) => {
    const filePath = process.platform === 'darwin' ? null : getFileFromArgv(argv);
    if (filePath) pendingOpenFile = filePath;
    createWindow();
  });
}

app.on('open-file', (event, filePath) => {
  event.preventDefault();
  pendingOpenFile = filePath;
  if (app.isReady()) createWindow();
});

app.whenReady().then(createWindow);
app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
app.on('activate', () => {
  if (!windows.length) createWindow();
});
