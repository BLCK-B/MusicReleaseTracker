"use strict";
/* eslint-disable no-undef */
import {app, BrowserWindow, Menu, shell, dialog} from "electron";
import {fileURLToPath} from "url";
import axios from "axios";
import windowStateKeeper from "electron-window-state";
import * as path from "path";
import * as fs from "fs";
import * as os from "os";
import {type ChildProcess, execFile} from "node:child_process";
import { BACKEND_URL } from "./src/types/constants.ts";

axios.defaults.baseURL = BACKEND_URL;

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const logFilePath = getLogPath();

function getLogPath() {
    let appDataPath: string;
    switch (process.platform) {
        case "win32":
            appDataPath = app.getPath("appData");
            break;
        case "darwin":
        case "linux":
            appDataPath = os.homedir();
            break;
        default:
            throw new Error("Unsupported OS");
    }
    return path.join(appDataPath, "MusicReleaseTracker", "errorlogs.txt");
}

app.disableHardwareAcceleration();

let externalEXE: ChildProcess | undefined;

function createWindow() {
    if (process.env.NODE_ENV !== "development") Menu.setApplicationMenu(null);

    // single instance allowed
    if (!app.requestSingleInstanceLock()) app.quit();

    const mainWindowState = windowStateKeeper({
        defaultWidth: 900,
        defaultHeight: 650,
    });

    const win = new BrowserWindow({
        icon: path.join(__dirname, "buildResources/MRTicon.ico"),
        show: false,
        backgroundColor: "#000000",
        width: mainWindowState.width,
        height: mainWindowState.height,
        minHeight: 500,
        minWidth: 720,
        x: mainWindowState.x,
        y: mainWindowState.y,
        webPreferences: {
            preload: path.join(__dirname, "electron-preload.ts"),
        },
    });

    mainWindowState.manage(win);

    win.webContents.setWindowOpenHandler(({url}) => {
        shell.openExternal(url);
        return {action: "deny"};
    });

    win.webContents.session.clearCache().then(() => {
        win.loadURL(BACKEND_URL);
    });

    win.once("ready-to-show", () => {
        win.show();
    });

    win.on("closed", () => {
        if (externalEXE) {
            externalEXE.kill();
        }
    });
}

async function checkBackendReady() {
    let attempts = 0;
    while (true) {
        try {
            const response = await axios.get("/api/isBackendReady");
            if (response.data === true) break;
            // eslint-disable-next-line no-unused-vars
        } catch (error) {
            console.log("Waiting for backend ready.");
        }
        await new Promise((resolve) => setTimeout(resolve, 10));
        attempts++;
        if (attempts === 150) {
            writeLog(`Backend connection timeout.`);
            electronStartErrorDialog({message: "Backend connection timeout."});
        }
    }
}

function writeLog(message: string) {
    const timestamp = new Date().toISOString();
    const logMessage = `${timestamp} - Electron log: ${message}\n`;
    console.log(logMessage);
    fs.appendFile(logFilePath, logMessage, (err: any) => {
        if (err) console.error("Error writing to log", err);
    });
}

function electronStartErrorDialog(error: any) {
    dialog.showErrorBox(
        `Error: ${error.message}`,
        `Please report this at the issue tracker.\n\nThe error logs file is located in: ${logFilePath}`
    );
    app.quit();
}

app.whenReady().then(async () => {
    // needs an open backend in dev to connect to
    if (process.env.NODE_ENV !== "development") {
        let currentDir = __dirname;
        // climb up until buildResources is present - necessary for portables
        for (let i = 0; i <= 2; ++i) {
            currentDir = path.dirname(currentDir);
            try {
                const contents = fs.readdirSync(currentDir);
                writeLog(`Contents at Level ${i}: ${currentDir} - ${contents}`);
                if (contents.includes("buildResources")) {
                    writeLog("buildResources is present");
                    const truePath = path.join(currentDir, "buildResources", "MusicReleaseTracker");
                    // set working directory to avoid breaking static resources of backend
                    const options = {
                        cwd: path.dirname(truePath),
                        detached: false,
                        stdio: 'ignore',
                    };
                    externalEXE = execFile(truePath, options);
                    break;
                }
            } catch (e) {
                writeLog(`Error reading directory ${e}`);
                electronStartErrorDialog(e);
            }
            if (i === 2) {
                writeLog("Backend executable not found.");
                electronStartErrorDialog({message: "Backend executable not found."});
            }
        }
    }

    await checkBackendReady();

    createWindow();

    app.on("activate", () => {
        if (BrowserWindow.getAllWindows().length === 0) {
            createWindow();
        }
    });
});

app.on("window-all-closed", () => {
    if (process.platform !== "darwin") {
        app.quit();
    }
});
