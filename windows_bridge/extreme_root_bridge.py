#!/usr/bin/env python3
"""
ExtremeRoot Bridge para Windows
Programa auxiliar autenticado para Extreme Root Manager (Samsung Galaxy S9 / S9+ / Note9 Snapdragon).

Funciones principales:
- Servidor HTTP local autenticado (USB adb reverse 127.0.0.1:8765 o Wi-Fi LAN).
- Detección real de dispositivos Samsung vía ADB y lectura de propiedades del sistema.
- Detección de Modo Download (VID_04E8&PID_685D) y controladores USB Samsung en Windows.
- Gestión segura de carpetas ExtremeRoot/ (S9, S9_PLUS, NOTE9, Drivers, Odin, Backups, Logs).
- Verificación SHA-256 de archivos transferidos y lanzamiento controlado de Odin tras confirmación.
"""

from __future__ import annotations

import datetime
import hashlib
import hmac
import json
import os
import platform
import re
import secrets
import shutil
import socket
import subprocess
import threading
import tkinter as tk
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from tkinter import filedialog, messagebox, scrolledtext
from typing import Any, Dict, List, Optional

BRIDGE_VERSION = "1.0.0"
DEFAULT_PORT = 8765
REQUIRED_FOLDERS = ["S9", "S9_PLUS", "NOTE9", "Drivers", "Odin", "Backups", "Logs"]
SUPPORTED_MODELS = {
    "SM-G960U", "SM-G960U1", "SM-G960W",
    "SM-G965U", "SM-G965U1", "SM-G965W",
    "SM-N960U", "SM-N960U1", "SM-N960W",
}


def compute_sha256(file_path: Path) -> str:
    h = hashlib.sha256()
    with file_path.open("rb") as f:
        while True:
            chunk = f.read(65536)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def run_cmd(args: List[str], timeout: int = 10) -> tuple[int, str, str]:
    try:
        creationflags = 0x08000000 if os.name == "nt" else 0  # CREATE_NO_WINDOW
        proc = subprocess.run(
            args,
            capture_output=True,
            text=True,
            timeout=timeout,
            creationflags=creationflags,
            encoding="utf-8",
            errors="replace",
        )
        return proc.returncode, proc.stdout.strip(), proc.stderr.strip()
    except FileNotFoundError:
        return 127, "", f"Ejecutable no encontrado: {args[0]}"
    except subprocess.TimeoutExpired:
        return 124, "", f"Tiempo agotado ejecutando: {' '.join(args)}"
    except Exception as exc:
        return 1, "", str(exc)


class ExtremeRootWorkspace:
    def __init__(self, root_dir: Path) -> None:
        self.root_dir = root_dir
        self.ensure_structure()

    def ensure_structure(self) -> None:
        self.root_dir.mkdir(parents=True, exist_ok=True)
        for folder in REQUIRED_FOLDERS:
            (self.root_dir / folder).mkdir(parents=True, exist_ok=True)

    def log_line(self, level: str, category: str, message: str) -> str:
        self.ensure_structure()
        now = datetime.datetime.now()
        date_str = now.strftime("%Y%m%d")
        ts_str = now.strftime("%Y-%m-%d %H:%M:%S")
        line = f"[{ts_str}] [{level}] [{category}] {message}"
        log_file = self.root_dir / "Logs" / f"bridge_{date_str}.log"
        with log_file.open("a", encoding="utf-8") as f:
            f.write(line + "\n")
        return line

    def find_odin_executable(self) -> Optional[Path]:
        odin_dir = self.root_dir / "Odin"
        if not odin_dir.exists():
            return None
        for p in sorted(odin_dir.rglob("*.exe")):
            if "odin" in p.name.lower():
                return p
        return None


class WindowsDeviceController:
    def __init__(self, workspace: ExtremeRootWorkspace, logger_cb) -> None:
        self.workspace = workspace
        self.log = logger_cb

    def find_adb_executable(self) -> Optional[str]:
        in_path = shutil.which("adb")
        if in_path:
            return in_path
        local_candidates = [
            self.workspace.root_dir / "adb.exe",
            Path.home() / "AppData" / "Local" / "Android" / "Sdk" / "platform-tools" / "adb.exe",
            Path("C:/platform-tools/adb.exe"),
        ]
        for cand in local_candidates:
            if cand.exists():
                return str(cand)
        return None

    def setup_adb_reverse(self, port: int) -> tuple[bool, str]:
        adb = self.find_adb_executable()
        if not adb:
            return False, "No se encontró 'adb'. Instala Android Platform Tools y agrégalo al PATH."
        code, out, err = run_cmd([adb, "reverse", f"tcp:{port}", f"tcp:{port}"], timeout=8)
        if code == 0:
            self.log("OK", "ADB", f"adb reverse tcp:{port} tcp:{port} configurado.")
            return True, f"Túnel USB adb reverse activo en puerto {port}."
        msg = err or out or "No se pudo configurar adb reverse (¿hay un dispositivo autorizado?)."
        self.log("ERROR", "ADB", msg)
        return False, msg

    def detect_samsung_drivers(self) -> bool:
        if os.name != "nt":
            return False
        code, out, _ = run_cmd(["pnputil", "/enum-drivers"], timeout=10)
        if code == 0:
            lower = out.lower()
            return "samsung" in lower and ("usb" in lower or "modem" in lower or "ssud" in lower)
        return False

    def detect_download_mode(self) -> List[str]:
        if os.name != "nt":
            return []
        ps_cmd = (
            "Get-PnpDevice -Status OK | "
            "Where-Object { $_.InstanceId -match 'VID_04E8&PID_685D' -or $_.FriendlyName -match 'SAMSUNG Mobile USB Modem' } | "
            "Select-Object -ExpandProperty FriendlyName"
        )
        code, out, _ = run_cmd(["powershell", "-NoProfile", "-Command", ps_cmd], timeout=10)
        if code == 0 and out:
            return [line.strip() for line in out.splitlines() if line.strip()]
        return []

    def list_adb_devices(self) -> tuple[bool, List[Dict[str, Any]]]:
        adb = self.find_adb_executable()
        if not adb:
            return False, []
        code, out, _ = run_cmd([adb, "devices", "-l"], timeout=8)
        if code != 0:
            return True, []

        devices: List[Dict[str, Any]] = []
        for line in out.splitlines()[1:]:
            line = line.strip()
            if not line:
                continue
            parts = line.split()
            serial = parts[0]
            state = parts[1] if len(parts) > 1 else "unknown"
            if state != "device":
                devices.append({
                    "serial": serial,
                    "state": state,
                    "model": "No autorizado" if state == "unauthorized" else state,
                    "product": "",
                    "bootloader": "",
                    "android_version": "",
                    "oneui_version": "",
                    "build_number": "",
                    "baseband": "",
                    "board_platform": "",
                    "battery_level": -1,
                    "available_storage_bytes": 0,
                })
                continue

            props = self._read_adb_props(adb, serial)
            battery = self._read_adb_battery(adb, serial)
            free_bytes = self._read_adb_free_data_bytes(adb, serial)
            devices.append({
                "serial": serial,
                "state": state,
                "model": props.get("ro.product.model", ""),
                "product": props.get("ro.build.product", ""),
                "bootloader": props.get("ro.bootloader", ""),
                "android_version": props.get("ro.build.version.release", ""),
                "oneui_version": props.get("ro.build.version.oneui", ""),
                "build_number": props.get("ro.build.PDA") or props.get("ro.build.display.id", ""),
                "baseband": props.get("gsm.version.baseband", ""),
                "board_platform": props.get("ro.board.platform", ""),
                "battery_level": battery,
                "available_storage_bytes": free_bytes,
            })
        return True, devices

    def _read_adb_props(self, adb: str, serial: str) -> Dict[str, str]:
        code, out, _ = run_cmd([adb, "-s", serial, "shell", "getprop"], timeout=10)
        props: Dict[str, str] = {}
        if code != 0:
            return props
        for line in out.splitlines():
            m = re.match(r"^\[([^\]]+)\]:\s*\[(.*)\]$", line.strip())
            if m:
                props[m.group(1)] = m.group(2)
        return props

    def _read_adb_battery(self, adb: str, serial: str) -> int:
        code, out, _ = run_cmd([adb, "-s", serial, "shell", "dumpsys battery"], timeout=8)
        if code == 0:
            m = re.search(r"level:\s*(\d+)", out)
            if m:
                return int(m.group(1))
        return -1

    def _read_adb_free_data_bytes(self, adb: str, serial: str) -> int:
        code, out, _ = run_cmd([adb, "-s", serial, "shell", "df -k /data"], timeout=8)
        if code == 0:
            lines = out.splitlines()
            if len(lines) >= 2:
                cols = lines[-1].split()
                if len(cols) >= 4 and cols[3].isdigit():
                    return int(cols[3]) * 1024
        return 0

    def create_adb_backup(self, serial: str) -> tuple[bool, str, str]:
        adb = self.find_adb_executable()
        if not adb or not serial:
            return False, "ADB o serial no disponible para respaldo.", ""
        stamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
        backup_path = self.workspace.root_dir / "Backups" / f"adb_backup_{serial}_{stamp}.txt"
        _, props_out, _ = run_cmd([adb, "-s", serial, "shell", "getprop"], timeout=10)
        _, pkgs_out, _ = run_cmd([adb, "-s", serial, "shell", "pm list packages -3"], timeout=10)
        _, parts_out, _ = run_cmd([adb, "-s", serial, "shell", "cat /proc/partitions"], timeout=8)

        content = (
            f"=== EXTREME ROOT BRIDGE BACKUP ({serial}) ===\n"
            f"Fecha: {stamp}\n\n"
            f"--- /proc/partitions ---\n{parts_out}\n\n"
            f"--- Paquetes de usuario ---\n{pkgs_out}\n\n"
            f"--- Propiedades getprop ---\n{props_out}\n"
        )
        backup_path.write_text(content, encoding="utf-8")
        self.log("OK", "BACKUP", f"Respaldo ADB guardado en {backup_path.name}")
        return True, f"Respaldo guardado en {backup_path.name}", f"Ubicación: {backup_path}"

    def verify_root_adb(self, serial: str) -> Dict[str, Any]:
        adb = self.find_adb_executable()
        if not adb or not serial:
            return {
                "uid_zero_confirmed": False,
                "su_paths": [],
                "supersu_installed": False,
                "privilege_output": "Dispositivo ADB no conectado",
            }
        _, which_su, _ = run_cmd([adb, "-s", serial, "shell", "ls -l /system/bin/su /system/xbin/su /sbin/su /su/bin/su 2>/dev/null"], timeout=6)
        su_paths = [line.split()[-1] for line in which_su.splitlines() if "su" in line and "No such" not in line]
        _, su_id, _ = run_cmd([adb, "-s", serial, "shell", "su -c id"], timeout=6)
        uid_zero = "uid=0" in su_id
        _, supersu_pkg, _ = run_cmd([adb, "-s", serial, "shell", "pm path eu.chainfire.supersu"], timeout=6)
        supersu_installed = "package:" in supersu_pkg
        _, mounts, _ = run_cmd([adb, "-s", serial, "shell", "mount | grep -E ' /system | /vendor | /odm '"], timeout=6)
        _, vboot, _ = run_cmd([adb, "-s", serial, "shell", "getprop ro.boot.verifiedbootstate"], timeout=6)
        _, flock, _ = run_cmd([adb, "-s", serial, "shell", "getprop ro.boot.flash.locked"], timeout=6)

        return {
            "uid_zero_confirmed": uid_zero,
            "su_paths": su_paths,
            "supersu_installed": supersu_installed,
            "supersu_version": "Detectado vía ADB" if supersu_installed else None,
            "privilege_output": su_id or "Binario su no disponible o permiso denegado",
            "system_mount": next((l for l in mounts.splitlines() if " /system " in l), "No visible"),
            "vendor_mount": next((l for l in mounts.splitlines() if " /vendor " in l), "No visible"),
            "odm_mount": next((l for l in mounts.splitlines() if " /odm " in l), "No visible"),
            "verified_boot": vboot or "Desconocido",
            "flash_locked": flock or "Desconocido",
        }

    def execute_stage(self, payload: Dict[str, Any]) -> tuple[bool, str, str]:
        stage = int(payload.get("stage", 0))
        serial = str(payload.get("serial", ""))
        model = str(payload.get("model", "")).upper()
        bootloader = str(payload.get("bootloader", "")).upper()
        files = payload.get("files", []) or []
        confirmed = bool(payload.get("confirmed_by_user", False))

        if model not in SUPPORTED_MODELS:
            msg = f"Bloqueo de seguridad: modelo '{model}' fuera de la lista blanca Snapdragon."
            self.log("SEGURIDAD", f"ETAPA_{stage}", msg)
            return False, msg, ""

        if stage in {5, 6, 7, 9} and not confirmed:
            msg = f"Etapa {stage} rechazada: requiere confirmación explícita del usuario."
            self.log("SEGURIDAD", f"ETAPA_{stage}", msg)
            return False, msg, ""

        adb = self.find_adb_executable()
        odin = self.workspace.find_odin_executable()

        if stage == 4:
            drivers_ok = self.detect_samsung_drivers()
            if not odin:
                return False, "Falta Odin3 compatible en ExtremeRoot/Odin/.", ""
            sha = compute_sha256(odin)
            self.log("OK", "ETAPA_4", f"Odin verificado: {odin.name} (SHA256 {sha[:16]}...)")
            return True, f"Herramientas listas · Odin: {odin.name} · Drivers Samsung: {'OK' if drivers_ok else 'Pendiente verificar'}", f"SHA-256 Odin: {sha}"

        if stage in {5, 7}:
            dl_devices = self.detect_download_mode()
            if not odin:
                return False, "No se encontró Odin3 en ExtremeRoot/Odin/.", ""
            if not dl_devices:
                if adb and serial:
                    run_cmd([adb, "-s", serial, "reboot", "download"], timeout=8)
                return False, "Modo Download (04E8:685D) no detectado aún. Se solicitó reinicio a Download Mode; vuelve a ejecutar tras conectar en Odin.", ""
            # Launch Odin safely for user-verified flashing without invoking unknown .bat/.exe scripts
            if os.name == "nt":
                subprocess.Popen([str(odin)], cwd=str(odin.parent))
            self.log("OK", f"ETAPA_{stage}", f"Odin iniciado con dispositivo en Modo Download ({dl_devices[0]}) y BL {bootloader}.")
            return True, f"Odin abierto para etapa {stage} ({dl_devices[0]}). Selecciona los archivos verificados de ExtremeRoot/.", f"Modelo={model}, BL={bootloader}"

        if stage in {6, 8, 9}:
            if not adb or not serial:
                return False, f"Se requiere dispositivo ADB autorizado para la etapa {stage}.", ""
            run_cmd([adb, "-s", serial, "shell", "mkdir -p /sdcard/ExtremeRoot"], timeout=6)
            pushed_notes: List[str] = []
            for rel in files:
                local_path = (self.workspace.root_dir / rel).resolve()
                if not str(local_path).startswith(str(self.workspace.root_dir.resolve())):
                    return False, f"Ruta fuera del espacio ExtremeRoot: {rel}", ""
                if not local_path.exists():
                    continue
                if local_path.suffix.lower() in {".bat", ".exe"}:
                    pushed_notes.append(f"En cuarentena (no auto-ejecutado): {local_path.name}")
                    continue
                if local_path.suffix.lower() == ".apk":
                    code, out, err = run_cmd([adb, "-s", serial, "install", "-r", str(local_path)], timeout=45)
                    pushed_notes.append(f"APK {local_path.name}: {'OK' if code == 0 else err or out}")
                else:
                    code, out, err = run_cmd([adb, "-s", serial, "push", str(local_path), f"/sdcard/ExtremeRoot/{local_path.name}"], timeout=90)
                    pushed_notes.append(f"Push {local_path.name}: {'OK' if code == 0 else err or out}")
            summary = " | ".join(pushed_notes) if pushed_notes else "Sin archivos locales transferibles."
            self.log("OK", f"ETAPA_{stage}", summary)
            return True, f"Etapa {stage} procesada en dispositivo {serial}.", summary

        return False, f"Etapa {stage} no gestionada por Bridge PC.", ""


class BridgeHttpServer(ThreadingHTTPServer):
    allow_reuse_address = True

    def __init__(self, server_address, handler_class, app_ref) -> None:
        self.app_ref = app_ref
        super().__init__(server_address, handler_class)


class BridgeRequestHandler(BaseHTTPRequestHandler):
    def log_message(self, format: str, *args: Any) -> None:
        return  # Keep stdout clean; logs go to GUI & ExtremeRoot/Logs/

    def _send_json(self, status_code: int, payload: Dict[str, Any]) -> None:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def _check_auth(self) -> bool:
        expected = self.server.app_ref.auth_token
        provided = self.headers.get("X-Bridge-Token", "")
        if not expected or not hmac.compare_digest(provided, expected):
            self._send_json(401, {"ok": False, "message": "Token X-Bridge-Token inválido o ausente."})
            return False
        return True

    def do_GET(self) -> None:
        if not self._check_auth():
            return
        if self.path == "/api/v1/health":
            ctrl: WindowsDeviceController = self.server.app_ref.controller
            ws: ExtremeRootWorkspace = self.server.app_ref.workspace
            adb_ok, adb_devices = ctrl.list_adb_devices()
            dl_devices = ctrl.detect_download_mode()
            odin_path = ctrl.find_odin_executable()
            self._send_json(200, {
                "ok": True,
                "bridge_version": BRIDGE_VERSION,
                "hostname": platform.node(),
                "adb_available": adb_ok,
                "samsung_drivers_installed": ctrl.detect_samsung_drivers(),
                "download_mode_detected": len(dl_devices) > 0,
                "download_mode_devices": dl_devices,
                "odin_detected": odin_path is not None,
                "odin_path": str(odin_path) if odin_path else "",
                "workspace_path": str(ws.root_dir),
                "adb_devices": adb_devices,
            })
            return
        self._send_json(404, {"ok": False, "message": "Endpoint no encontrado."})

    def do_POST(self) -> None:
        if not self._check_auth():
            return

        if self.path == "/api/v1/upload":
            self._handle_upload()
            return

        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length) if length > 0 else b"{}"
        try:
            payload = json.loads(body.decode("utf-8"))
        except Exception:
            self._send_json(400, {"ok": False, "message": "JSON inválido."})
            return

        ctrl: WindowsDeviceController = self.server.app_ref.controller
        if self.path == "/api/v1/backup":
            ok, msg, out = ctrl.create_adb_backup(str(payload.get("serial", "")))
            self._send_json(200 if ok else 400, {"ok": ok, "message": msg, "output": out})
        elif self.path == "/api/v1/verify-root":
            res = ctrl.verify_root_adb(str(payload.get("serial", "")))
            self._send_json(200, {"ok": True, "message": "Verificación ADB ejecutada.", "output": json.dumps(res)})
        elif self.path == "/api/v1/stage/execute":
            ok, msg, out = ctrl.execute_stage(payload)
            self._send_json(200 if ok else 400, {"ok": ok, "message": msg, "output": out})
        else:
            self._send_json(404, {"ok": False, "message": "Endpoint POST no encontrado."})

    def _handle_upload(self) -> None:
        folder = self.headers.get("X-Target-Folder", "Logs").strip()
        if folder not in REQUIRED_FOLDERS:
            folder = "Logs"
        raw_name = self.headers.get("X-File-Name", f"upload_{int(datetime.datetime.now().timestamp())}.bin")
        safe_name = re.sub(r"[^A-Za-z0-9._-]", "_", raw_name)
        expected_sha = self.headers.get("X-Expected-Sha256", "").strip().lower()
        length = int(self.headers.get("Content-Length", "0"))

        ws: ExtremeRootWorkspace = self.server.app_ref.workspace
        dest_path = ws.root_dir / folder / safe_name
        with dest_path.open("wb") as f:
            remaining = length
            while remaining > 0:
                chunk = self.rfile.read(min(65536, remaining))
                if not chunk:
                    break
                f.write(chunk)
                remaining -= len(chunk)

        actual_sha = compute_sha256(dest_path)
        if expected_sha and actual_sha != expected_sha:
            dest_path.unlink(missing_ok=True)
            self.server.app_ref.append_gui_log("ERROR", "UPLOAD", f"SHA-256 no coincide para {safe_name}; archivo descartado.")
            self._send_json(400, {"ok": False, "message": f"Fallo de integridad SHA-256 en {safe_name}."})
            return

        self.server.app_ref.append_gui_log("OK", "UPLOAD", f"Archivo sincronizado en {folder}/{safe_name} (SHA256 OK).")
        self._send_json(200, {"ok": True, "message": f"Recibido {folder}/{safe_name}", "output": actual_sha})


class ExtremeRootBridgeApp:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.root.title("ExtremeRoot Bridge · Windows Companion")
        self.root.geometry("860x640")
        self.root.configure(bg="#07090D")

        default_ws = Path.home() / "ExtremeRoot"
        self.workspace = ExtremeRootWorkspace(default_ws)
        self.auth_token = secrets.token_urlsafe(18)
        self.port = DEFAULT_PORT
        self.controller = WindowsDeviceController(self.workspace, self.append_gui_log)
        self.httpd: Optional[BridgeHttpServer] = None

        self._build_ui()
        self.start_server()
        self.refresh_status()

    def _build_ui(self) -> None:
        bg_dark = "#07090D"
        bg_card = "#121822"
        accent = "#00A8FF"
        fg_text = "#F0F6FC"
        fg_muted = "#9FB0C7"

        header = tk.Frame(self.root, bg=bg_card, padx=16, pady=12, highlightbackground=accent, highlightthickness=1)
        header.pack(fill="x", padx=14, pady=(14, 8))

        tk.Label(header, text="EXTREMEROUT BRIDGE · WINDOWS", font=("Segoe UI", 15, "bold"), fg=accent, bg=bg_card).pack(anchor="w")
        tk.Label(header, text="Puente USB/Wi-Fi autenticado para Samsung S9 / S9+ / Note9 Snapdragon (Extreme Syndicate)", font=("Segoe UI", 9), fg=fg_muted, bg=bg_card).pack(anchor="w")

        conn_frame = tk.Frame(self.root, bg=bg_card, padx=14, pady=10, highlightbackground="#283548", highlightthickness=1)
        conn_frame.pack(fill="x", padx=14, pady=6)

        lan_ip = self._detect_lan_ip()
        self.lbl_conn = tk.Label(
            conn_frame,
            text=f"IP LAN: {lan_ip}   |   Puerto: {self.port}   |   USB: adb reverse tcp:{self.port}",
            font=("Consolas", 10, "bold"),
            fg=fg_text,
            bg=bg_card,
        )
        self.lbl_conn.pack(anchor="w")

        token_row = tk.Frame(conn_frame, bg=bg_card)
        token_row.pack(fill="x", pady=(6, 0))
        self.token_var = tk.StringVar(value=self.auth_token)
        tk.Label(token_row, text="Token Bridge:", font=("Segoe UI", 9, "bold"), fg=fg_muted, bg=bg_card).pack(side="left")
        tk.Entry(token_row, textvariable=self.token_var, state="readonly", readonlybackground="#0E131B", fg=accent, font=("Consolas", 10), width=32).pack(side="left", padx=8)
        tk.Button(token_row, text="Copiar Token", command=self.copy_token, bg=accent, fg=bg_dark, font=("Segoe UI", 9, "bold"), relief="flat", padx=10).pack(side="left", padx=4)
        tk.Button(token_row, text="Regenerar", command=self.regenerate_token, bg="#1D2635", fg=fg_text, font=("Segoe UI", 9), relief="flat", padx=10).pack(side="left", padx=4)

        btn_row = tk.Frame(self.root, bg=bg_dark)
        btn_row.pack(fill="x", padx=14, pady=6)

        actions = [
            ("Detectar Samsung / Estado", self.refresh_status, accent, bg_dark),
            ("Activar USB adb reverse", self.activate_adb_reverse, "#1D2635", fg_text),
            ("Cambiar carpeta ExtremeRoot/", self.choose_workspace, "#1D2635", fg_text),
            ("Abrir Odin (manual)", self.open_odin_manual, "#1D2635", fg_text),
        ]
        for label, cmd, b_bg, b_fg in actions:
            tk.Button(btn_row, text=label, command=cmd, bg=b_bg, fg=b_fg, font=("Segoe UI", 9, "bold"), relief="flat", padx=12, pady=7).pack(side="left", padx=(0, 8))

        self.lbl_status = tk.Label(self.root, text="Estado: iniciando...", font=("Consolas", 9), fg=fg_muted, bg=bg_dark, justify="left", anchor="w")
        self.lbl_status.pack(fill="x", padx=16, pady=4)

        self.log_box = scrolledtext.ScrolledText(
            self.root,
            bg="#0B0F16",
            fg=fg_text,
            insertbackground=accent,
            font=("Consolas", 9),
            relief="flat",
            highlightbackground="#283548",
            highlightthickness=1,
        )
        self.log_box.pack(fill="both", expand=True, padx=14, pady=(4, 14))

    def _detect_lan_ip(self) -> str:
        try:
            with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
                s.connect(("8.8.8.8", 80))
                return s.getsockname()[0]
        except Exception:
            return "127.0.0.1"

    def append_gui_log(self, level: str, category: str, message: str) -> None:
        line = self.workspace.log_line(level, category, message)
        self.root.after(0, self._insert_log_text, line)

    def _insert_log_text(self, line: str) -> None:
        self.log_box.insert("end", line + "\n")
        self.log_box.see("end")

    def start_server(self) -> None:
        try:
            self.httpd = BridgeHttpServer(("0.0.0.0", self.port), BridgeRequestHandler, self)
            t = threading.Thread(target=self.httpd.serve_forever, daemon=True)
            t.start()
            self.append_gui_log("OK", "SERVER", f"Servidor Bridge escuchando en 0.0.0.0:{self.port}")
        except Exception as exc:
            self.append_gui_log("ERROR", "SERVER", f"No se pudo iniciar servidor HTTP: {exc}")

    def copy_token(self) -> None:
        self.root.clipboard_clear()
        self.root.clipboard_append(self.auth_token)
        self.append_gui_log("INFO", "AUTH", "Token copiado al portapapeles.")

    def regenerate_token(self) -> None:
        self.auth_token = secrets.token_urlsafe(18)
        self.token_var.set(self.auth_token)
        self.append_gui_log("SEGURIDAD", "AUTH", "Token de autenticación regenerado.")

    def choose_workspace(self) -> None:
        selected = filedialog.askdirectory(title="Seleccionar carpeta raíz ExtremeRoot")
        if selected:
            self.workspace = ExtremeRootWorkspace(Path(selected) / "ExtremeRoot")
            self.controller = WindowsDeviceController(self.workspace, self.append_gui_log)
            self.append_gui_log("INFO", "WORKSPACE", f"Espacio actualizado: {self.workspace.root_dir}")
            self.refresh_status()

    def activate_adb_reverse(self) -> None:
        ok, msg = self.controller.setup_adb_reverse(self.port)
        messagebox.showinfo("ExtremeRoot Bridge", msg) if ok else messagebox.showwarning("ExtremeRoot Bridge", msg)

    def open_odin_manual(self) -> None:
        odin = self.workspace.find_odin_executable()
        if not odin:
            messagebox.showwarning("Odin", f"No se encontró Odin3*.exe dentro de {self.workspace.root_dir / 'Odin'}")
            return
        if messagebox.askyesno("Confirmar lanzamiento de Odin", f"¿Deseas abrir {odin.name}?\nVerifica el modelo y el bootloader antes de flashear."):
            subprocess.Popen([str(odin)], cwd=str(odin.parent))
            self.append_gui_log("INFO", "ODIN", f"Usuario inició {odin.name} manualmente.")

    def refresh_status(self) -> None:
        def worker() -> None:
            adb_ok, devices = self.controller.list_adb_devices()
            dl = self.controller.detect_download_mode()
            drivers = self.controller.detect_samsung_drivers()
            odin = self.workspace.find_odin_executable()
            summary = (
                f"Workspace: {self.workspace.root_dir}\n"
                f"ADB: {'OK' if adb_ok else 'No encontrado'}  |  "
                f"Drivers Samsung: {'Detectados' if drivers else 'No verificados'}  |  "
                f"Download Mode: {', '.join(dl) if dl else 'No'}  |  "
                f"Odin: {odin.name if odin else 'No importado'}  |  "
                f"Dispositivos ADB: {len(devices)}"
            )
            self.root.after(0, lambda: self.lbl_status.config(text=summary))
            if devices:
                for d in devices:
                    self.append_gui_log("INFO", "ADB", f"{d['serial']} ({d['state']}) · {d['model']} · BL={d['bootloader']} · Bat={d['battery_level']}%")
            else:
                self.append_gui_log("INFO", "SCAN", "Escaneo completado: sin dispositivos ADB activos.")

        threading.Thread(target=worker, daemon=True).start()


def main() -> None:
    root = tk.Tk()
    ExtremeRootBridgeApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()
