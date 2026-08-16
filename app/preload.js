/*
 * Desktop wrapper modifications Copyright (C) 2026 Nerding and Hoarding.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

'use strict';

const { contextBridge, ipcRenderer } = require('electron');

let lastSavedFilePath = null;
const startupCircuit = ipcRenderer.sendSync('get-start-circuit');

contextBridge.exposeInMainWorld('startCircuitText', startupCircuit ? startupCircuit.text : null);
contextBridge.exposeInMainWorld('startCircuitFileName', startupCircuit ? startupCircuit.name : null);
if (startupCircuit) lastSavedFilePath = startupCircuit.filePath;

contextBridge.exposeInMainWorld('showSaveDialog', (defaultPath) =>
  ipcRenderer.invoke('show-save-dialog', defaultPath));

contextBridge.exposeInMainWorld('saveFile', (file, data, encoding) => {
  if (file && file.filePath) lastSavedFilePath = String(file.filePath);
  return ipcRenderer.invoke('save-file', lastSavedFilePath, data, encoding)
    .catch((error) => window.alert(error.message));
});

contextBridge.exposeInMainWorld('openFile', (callback) => {
  ipcRenderer.invoke('open-file').then((result) => {
    if (!result) return;
    lastSavedFilePath = result.filePath;
    callback(result.text, result.name);
  }).catch((error) => window.alert(error.message));
});

contextBridge.exposeInMainWorld('toggleDevTools', () => ipcRenderer.send('toggle-dev-tools'));
contextBridge.exposeInMainWorld('newWindow', () => ipcRenderer.send('new-window'));
