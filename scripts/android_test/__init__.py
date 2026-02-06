"""
Android Test Core - 设备与应用管理模块

提供设备连接、应用管理、日志收集等核心功能
"""

import subprocess
import time
import os
from dataclasses import dataclass
from typing import Optional, Dict, List, Any, Callable
from enum import Enum
import logging

logger = logging.getLogger(__name__)


class DeviceState(Enum):
    """设备状态枚举"""

    CONNECTED = "connected"
    DISCONNECTED = "disconnected"
    OFFLINE = "offline"
    UNAUTHORIZED = "unauthorized"


@dataclass
class DeviceInfo:
    """设备信息数据类"""

    serial: str
    state: DeviceState
    product: str
    model: str
    device: str
    transport_id: str

    @property
    def name(self) -> str:
        return f"{self.product}_{self.model}"


class DeviceManager:
    """
    设备管理器

    功能:
    - 获取设备列表
    - 连接/断开设备
    - 获取设备信息
    - 管理设备状态
    """

    def __init__(self, serial: Optional[str] = None):
        self.serial = serial
        self._default_serial: Optional[str] = None

    @property
    def current_serial(self) -> str:
        """获取当前设备序列号"""
        if self.serial:
            return self.serial
        if self._default_serial:
            return self._default_serial
        raise RuntimeError("No device specified. Set serial or connect a device first.")

    @current_serial.setter
    def current_serial(self, value: str):
        """设置当前设备序列号"""
        self.serial = value

    def get_devices(self) -> List[DeviceInfo]:
        """
        获取所有已连接的设备

        Returns:
            DeviceInfo列表
        """
        result = subprocess.run(
            ["adb", "devices", "-l"], capture_output=True, text=True
        )

        devices = []
        lines = result.stdout.strip().split("\n")[1:]  # 跳过标题行

        for line in lines:
            if not line.strip():
                continue

            parts = line.split()
            if len(parts) < 2:
                continue

            serial = parts[0]
            state_str = parts[1]

            # 解析设备信息
            info = {}
            for part in parts[2:]:
                if ":" in part:
                    key, value = part.split(":", 1)
                    info[key] = value

            # 确定设备状态
            if state_str == "device":
                state = DeviceState.CONNECTED
            elif state_str == "offline":
                state = DeviceState.OFFLINE
            elif state_str == "unauthorized":
                state = DeviceState.UNAUTHORIZED
            else:
                state = DeviceState.DISCONNECTED

            devices.append(
                DeviceInfo(
                    serial=serial,
                    state=state,
                    product=info.get("product", ""),
                    model=info.get("model", ""),
                    device=info.get("device", ""),
                    transport_id=info.get("transport_id", ""),
                )
            )

        return devices

    def get_first_available(self) -> Optional[DeviceInfo]:
        """获取第一个可用的设备"""
        for device in self.get_devices():
            if device.state == DeviceState.CONNECTED:
                self.serial = device.serial
                return device
        return None

    def get_device_info(self) -> Optional[DeviceInfo]:
        """获取当前设备信息"""
        devices = self.get_devices()
        for device in devices:
            if device.serial == self.current_serial:
                return device
        return None

    def is_connected(self) -> bool:
        """检查设备是否连接"""
        info = self.get_device_info()
        return info is not None and info.state == DeviceState.CONNECTED

    @staticmethod
    def wait_for_connection(timeout: float = 30) -> bool:
        """
        等待设备连接

        Args:
            timeout: 超时时间(秒)

        Returns:
            是否连接成功
        """
        start = time.time()
        while time.time() - start < timeout:
            manager = DeviceManager()
            device = manager.get_first_available()
            if device:
                return True
            time.sleep(1)
        return False


class AppManager:
    """
    应用管理器

    功能:
    - 安装/卸载应用
    - 启动/停止应用
    - 管理应用数据
    - 获取应用状态
    """

    def __init__(self, device_manager: DeviceManager, package_name: str):
        self.device = device_manager
        self.package = package_name

    @property
    def serial(self) -> str:
        return self.device.current_serial

    def _run_adb(self, *args) -> subprocess.CompletedProcess:
        """执行ADB命令"""
        cmd = ["adb", "-s", self.serial] + list(args)
        return subprocess.run(cmd, capture_output=True, text=True)

    def install(self, apk_path: str, reinstall: bool = False) -> bool:
        """
        安装应用

        Args:
            apk_path: APK文件路径
            reinstall: 是否重新安装

        Returns:
            是否安装成功
        """
        cmd = ["install"]
        if reinstall:
            cmd.append("-r")
        cmd.append(apk_path)

        result = self._run_adb(*cmd)
        return "Success" in result.stdout or "INSTALL_SUCCESS" in result.stdout

    def uninstall(self, keep_data: bool = False) -> bool:
        """
        卸载应用

        Args:
            keep_data: 是否保留数据

        Returns:
            是否卸载成功
        """
        cmd = ["uninstall"]
        if keep_data:
            cmd.append("-k")
        cmd.append(self.package)

        result = self._run_adb(*cmd)
        return "Success" in result.stdout

    def clear_data(self) -> bool:
        """清除应用数据"""
        result = self._run_adb("shell", "pm", "clear", self.package)
        return result.returncode == 0

    def start(self, activity: Optional[str] = None) -> bool:
        """
        启动应用

        Args:
            activity: Activity名称 (默认使用LAUNCHER)

        Returns:
            是否启动成功
        """
        if activity:
            result = self._run_adb(
                "shell", "am", "start", "-n", f"{self.package}/{activity}"
            )
        else:
            result = self._run_adb(
                "shell",
                "am",
                "start",
                "-a",
                "android.intent.action.MAIN",
                "-c",
                "android.intent.category.LAUNCHER",
            )
        return result.returncode == 0

    def force_stop(self) -> bool:
        """强制停止应用"""
        result = self._run_adb("shell", "am", "force-stop", self.package)
        return result.returncode == 0

    def is_running(self) -> bool:
        """检查应用是否运行"""
        result = self._run_adb("shell", "pidof", self.package)
        return result.stdout.strip() != ""

    def get_pid(self) -> Optional[int]:
        """获取应用PID"""
        result = self._run_adb("shell", "pidof", self.package)
        pid_str = result.stdout.strip()
        if pid_str:
            return int(pid_str)
        return None

    def get_version(self) -> Optional[str]:
        """获取应用版本"""
        result = self._run_adb(
            "shell", "dumpsys", "package", self.package, "|", "grep", "versionName"
        )
        # 简化处理
        return None

    def grant_permission(self, permission: str) -> bool:
        """授予权限"""
        result = self._run_adb("shell", "pm", "grant", self.package, permission)
        return result.returncode == 0

    def get_package_path(self) -> Optional[str]:
        """获取APK安装路径"""
        result = self._run_adb("shell", "pm", "path", self.package)
        if "package:" in result.stdout:
            return result.stdout.split("package:")[1].strip()
        return None


class Logcat:
    """
    日志管理器

    功能:
    - 实时日志监控
    - 日志过滤
    - 日志导出
    - 关键字匹配
    """

    def __init__(self, device_manager: DeviceManager, package_name: str):
        self.device = device_manager
        self.package = package_name
        self._process: Optional[subprocess.Popen] = None

    @property
    def serial(self) -> str:
        return self.device.current_serial

    def start(self, tags: Optional[List[str]] = None) -> subprocess.Popen:
        """
        开始日志采集

        Args:
            tags: 过滤标签列表

        Returns:
            日志进程
        """
        cmd = [
            "adb",
            "-s",
            self.serial,
            "logcat",
            "--pid=str(self.pid())" if self.package else "",
        ]

        # 添加标签过滤
        if tags:
            for tag in tags:
                cmd.extend(["--debug", tag])

        self._process = subprocess.Popen(
            cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True
        )
        return self._process

    def stop(self):
        """停止日志采集"""
        if self._process:
            self._process.terminate()
            self._process.wait()
            self._process = None

    def get_output(self, timeout: float = 5) -> str:
        """获取日志输出"""
        if not self._process:
            return ""

        try:
            stdout, _ = self._process.communicate(timeout=timeout)
            return stdout
        except subprocess.TimeoutExpired:
            return ""

    def filter(self, keywords: List[str], timeout: float = 5) -> List[str]:
        """
        过滤日志

        Args:
            keywords: 关键字列表
            timeout: 超时时间

        Returns:
            匹配的日志行
        """
        output = self.get_output(timeout)
        lines = output.split("\n")

        result = []
        for line in lines:
            for keyword in keywords:
                if keyword.lower() in line.lower():
                    result.append(line)
                    break

        return result

    def find_error(self, timeout: float = 5) -> List[str]:
        """查找错误日志"""
        return self.filter(["error", "exception", "fatal", "crash"], timeout)

    def export(self, filepath: str, duration: float = 10):
        """
        导出日志到文件

        Args:
            filepath: 输出文件路径
            duration: 采集时长(秒)
        """
        self.start()
        time.sleep(duration)
        self.stop()

        with open(filepath, "w") as f:
            f.write(self.get_output())

    def pid(self) -> Optional[int]:
        """获取应用PID"""
        result = subprocess.run(
            ["adb", "-s", self.serial, "shell", "pidof", self.package],
            capture_output=True,
            text=True,
        )
        pid_str = result.stdout.strip()
        if pid_str:
            return int(pid_str)
        return None


class Screen:
    """
    屏幕管理

    功能:
    - 获取屏幕尺寸
    - 截图
    - 屏幕旋转
    - 点击/滑动
    """

    def __init__(self, device_manager: DeviceManager):
        self.device = device_manager

    @property
    def serial(self) -> str:
        return self.device.current_serial

    def get_size(self) -> tuple[int, int]:
        """获取屏幕尺寸 (width, height)"""
        result = subprocess.run(
            ["adb", "-s", self.serial, "shell", "wm", "size"],
            capture_output=True,
            text=True,
        )

        if "Physical size:" in result.stdout:
            size_str = result.stdout.split("Physical size:")[1].strip()
            width, height = map(int, size_str.split("x"))
            return width, height
        return 1080, 1920  # 默认值

    def get_density(self) -> int:
        """获取屏幕密度"""
        result = subprocess.run(
            ["adb", "-s", self.serial, "shell", "wm", "density"],
            capture_output=True,
            text=True,
        )

        if "Physical density:" in result.stdout:
            return int(result.stdout.split("Physical density:")[1].strip())
        return 440  # 默认值

    def tap(self, x: int, y: int):
        """点击坐标"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", str(x), str(y)]
        )

    def tap_percent(self, x_percent: float, y_percent: float):
        """按百分比点击"""
        width, height = self.get_size()
        x = int(width * x_percent)
        y = int(height * y_percent)
        self.tap(x, y)

    def swipe(self, x1: int, y1: int, x2: int, y2: int, duration: int = 300):
        """滑动"""
        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "input",
                "swipe",
                str(x1),
                str(y1),
                str(x2),
                str(y2),
                str(duration),
            ]
        )

    def swipe_percent(
        self,
        x1_percent: float,
        y1_percent: float,
        x2_percent: float,
        y2_percent: float,
        duration: int = 300,
    ):
        """按百分比滑动"""
        width, height = self.get_size()
        x1 = int(width * x1_percent)
        y1 = int(height * y1_percent)
        x2 = int(width * x2_percent)
        y2 = int(height * y2_percent)
        self.swipe(x1, y1, x2, y2, duration)

    def screenshot(self, filepath: str = "/sdcard/screenshot.png"):
        """截图"""
        subprocess.run(["adb", "-s", self.serial, "shell", "screencap", "-p", filepath])

        # 拉取到本地
        subprocess.run(["adb", "-s", self.serial, "pull", filepath, filepath])

    def press_key(self, key: str):
        """按键"""
        subprocess.run(["adb", "-s", self.serial, "shell", "input", "keyevent", key])

    def enter_text(self, text: str):
        """输入文本"""
        # 处理特殊字符
        escaped = text.replace(" ", "\\s")
        subprocess.run(["adb", "-s", self.serial, "shell", "input", "text", escaped])


class Wait:
    """
    等待条件工具

    功能:
    - 等待元素出现
    - 等待进程启动
    - 等待网络响应
    - 自定义条件等待
    """

    def __init__(self, device_manager: DeviceManager):
        self.device = device_manager

    def for_element(self, timeout: float = 10, interval: float = 0.5, **kwargs) -> bool:
        """
        等待元素出现

        Args:
            timeout: 超时时间
            interval: 检查间隔

        Returns:
            是否找到元素
        """
        start = time.time()
        while time.time() - start < timeout:
            # TODO: 实现元素检查
            time.sleep(interval)
        return False

    def for_process(self, timeout: float = 30) -> bool:
        """等待进程启动"""
        app = AppManager(self.device, "org.wedevs.gomokurainstorm")
        start = time.time()
        while time.time() - start < timeout:
            if app.is_running():
                return True
            time.sleep(1)
        return False

    def for_text(self, text: str, timeout: float = 10) -> bool:
        """等待文本出现"""
        start = time.time()
        while time.time() - start < timeout:
            result = subprocess.run(
                [
                    "adb",
                    "-s",
                    self.device.current_serial,
                    "shell",
                    "grep",
                    text,
                    "/dev/null",
                ],
                capture_output=True,
            )
            if result.returncode == 0:
                return True
            time.sleep(0.5)
        return False

    def for_network(
        self, host: str = "10.0.2.2", port: int = 8765, timeout: float = 10
    ) -> bool:
        """等待网络服务"""
        import socket

        start = time.time()
        while time.time() - start < timeout:
            try:
                sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
                sock.settimeout(1)
                result = sock.connect_ex((host, port))
                sock.close()
                if result == 0:
                    return True
            except:
                pass
            time.sleep(1)
        return False

    def for_condition(
        self,
        condition: "Callable[[], bool]",
        timeout: float = 10,
        interval: float = 0.5,
    ) -> bool:
        """
        等待自定义条件

        Args:
            condition: 条件函数 (返回bool)
            timeout: 超时时间
            interval: 检查间隔

        Returns:
            条件是否满足
        """
        start = time.time()
        while time.time() - start < timeout:
            if condition():
                return True
            time.sleep(interval)
        return False


def create_test_environment(package: str = "org.wedevs.gomokurainstorm"):
    """
    创建测试环境

    Returns:
        包含所有管理器的字典
    """
    device_manager = DeviceManager()
    device = device_manager.get_first_available()

    if not device:
        raise RuntimeError("No Android device found")

    return {
        "device_manager": device_manager,
        "app": AppManager(device_manager, package),
        "logcat": Logcat(device_manager, package),
        "screen": Screen(device_manager),
        "wait": Wait(device_manager),
        "package": package,
        "device": device,
    }
