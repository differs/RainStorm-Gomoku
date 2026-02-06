#!/usr/bin/env python3
"""
Rainstorm Server Stress Test Suite

This script performs various stress tests on the Rainstorm Gomoku server.
"""

import asyncio
import argparse
import json
import random
import statistics
import time
import uuid
import websockets
from dataclasses import dataclass, field
from typing import List, Optional, Dict, Any
from datetime import datetime


@dataclass
class TestResult:
    """Results from a single test run"""

    test_name: str
    duration_seconds: float
    total_operations: int
    operations_per_second: float
    success_count: int
    error_count: int
    latency_ms: Dict[str, float]
    errors: List[str] = field(default_factory=list)


class RainstormClient:
    """WebSocket client for Rainstorm server testing"""

    def __init__(self, host: str, port: int, player_id: Optional[str] = None):
        self.host = host
        self.port = port
        self.player_id = player_id or f"stress_test_{uuid.uuid4().hex[:12]}"
        self.uri = f"ws://{host}:{port}/ws"
        self.websocket: Optional[websockets.WebSocketClientProtocol] = None
        self.message_times: Dict[str, float] = {}

    async def connect(self) -> bool:
        """Establish WebSocket connection"""
        try:
            self.websocket = await asyncio.wait_for(
                websockets.connect(self.uri), timeout=5.0
            )
            await self.send_handshake()
            return True
        except Exception as e:
            print(f"Connection failed: {e}")
            return False

    async def send_handshake(self):
        """Send handshake message"""
        msg = {
            "type": "handshake",
            "public_key": self.player_id,
            "timestamp": int(time.time() * 1000),
        }
        await self.send_message(msg)

    async def send_message(self, message: Dict[str, Any]):
        """Send a message and record timestamp"""
        if self.websocket:
            self.message_times[message.get("type", "unknown")] = time.time()
            await self.websocket.send(json.dumps(message))

    async def receive_message(self, timeout: float = 5.0) -> Optional[Dict]:
        """Receive a message and record latency"""
        try:
            msg = await asyncio.wait_for(self.websocket.recv(), timeout=timeout)
            return json.loads(msg)
        except asyncio.TimeoutError:
            return None

    async def close(self):
        """Close the connection"""
        if self.websocket:
            await self.websocket.close()


class StressTestSuite:
    """Stress test suite for Rainstorm server"""

    def __init__(self, host: str, port: int):
        self.host = host
        self.port = port
        self.results: List[TestResult] = []

    async def test_connection_flood(
        self, count: int, concurrency: int = 10
    ) -> TestResult:
        """Test connection flood resilience"""
        print(f"\n{'=' * 60}")
        print(f"CONNECTION FLOOD TEST: {count} connections")
        print(f"{'=' * 60}")

        start_time = time.time()
        success = 0
        errors = []

        async def connect_client(client_id: int) -> tuple:
            client = RainstormClient(self.host, self.port, f"flood_{client_id}")
            try:
                connected = await client.connect()
                if connected:
                    await asyncio.sleep(0.1)
                    await client.close()
                    return (True, None)
                return (False, "Connection returned false")
            except Exception as e:
                return (False, str(e))

        for i in range(0, count, concurrency):
            batch = list(range(i, min(i + concurrency, count)))
            tasks = [connect_client(cid) for cid in batch]
            results = await asyncio.gather(*tasks, return_exceptions=True)
            for j, result in enumerate(results):
                if isinstance(result, tuple):
                    if result[0]:
                        success += 1
                    else:
                        errors.append(f"Client {batch[j]}: {result[1]}")

        duration = time.time() - start_time
        ops_per_sec = count / duration if duration > 0 else 0

        print(f"Completed: {success}/{count} connections in {duration:.2f}s")
        print(f"Throughput: {ops_per_sec:.2f} connections/second")

        return TestResult(
            test_name="connection_flood",
            duration_seconds=duration,
            total_operations=count,
            operations_per_second=ops_per_sec,
            success_count=success,
            error_count=count - success,
            latency_ms={"min": 0, "max": 0, "avg": 0, "p50": 0, "p95": 0, "p99": 0},
            errors=errors[:10],
        )

    async def test_message_throughput(
        self, duration: int = 30, num_clients: int = 10
    ) -> TestResult:
        """Test message throughput with persistent connections"""
        print(f"\n{'=' * 60}")
        print(f"MESSAGE THROUGHPUT TEST: {duration}s, {num_clients} clients")
        print(f"{'=' * 60}")

        start_time = time.time()
        total_messages = 0
        latency_samples = []
        errors = []

        async def client_worker(client_id: int):
            client = RainstormClient(self.host, self.port, f"throughput_{client_id}")

            try:
                if not await client.connect():
                    return ["Connection failed"]

                # Authenticate
                for _ in range(5):
                    msg = await client.receive_message(timeout=1.0)
                    if msg and msg.get("type") == "handshake_ok":
                        break

                # Send ping messages
                end_time = start_time + duration
                while time.time() < end_time:
                    try:
                        await client.send_message(
                            {"type": "ping", "timestamp": int(time.time() * 1000)}
                        )
                        response = await client.receive_message(timeout=2.0)
                        if response and response.get("type") == "pong":
                            latency_samples.append(time.time() - start_time)
                            total_messages += 1
                        await asyncio.sleep(0.05)
                    except Exception as e:
                        if random.random() < 0.01:
                            errors.append(f"Client {client_id}: {str(e)}")

                await client.close()

            except Exception as e:
                return [f"Worker error: {str(e)}"]

        tasks = [client_worker(w) for w in range(num_clients)]
        results = await asyncio.gather(*tasks, return_exceptions=True)

        for result in results:
            if isinstance(result, list):
                latency_samples.extend(result)

        duration = time.time() - start_time
        ops_per_sec = total_messages / duration if duration > 0 else 0

        if latency_samples:
            sorted_lat = sorted(latency_samples)
            latency_ms = {
                "min": sorted_lat[0] * 1000,
                "max": sorted_lat[-1] * 1000,
                "avg": statistics.mean(sorted_lat) * 1000,
                "p50": sorted_lat[int(len(sorted_lat) * 0.50)] * 1000,
                "p95": sorted_lat[int(len(sorted_lat) * 0.95)] * 1000,
                "p99": sorted_lat[int(len(sorted_lat) * 0.99)] * 1000,
            }
        else:
            latency_ms = {"min": 0, "max": 0, "avg": 0, "p50": 0, "p95": 0, "p99": 0}

        print(f"Completed: {total_messages} messages in {duration:.2f}s")
        print(f"Throughput: {ops_per_sec:.2f} messages/second")
        print(f"Avg Latency: {latency_ms['avg']:.2f}ms, P95: {latency_ms['p95']:.2f}ms")

        return TestResult(
            test_name="message_throughput",
            duration_seconds=duration,
            total_operations=total_messages,
            operations_per_second=ops_per_sec,
            success_count=total_messages,
            error_count=len(errors),
            latency_ms=latency_ms,
            errors=errors[:10],
        )

    async def run_all_tests(
        self,
        connection_count: int = 100,
        throughput_duration: int = 30,
        matchmaking_players: int = 20,
    ):
        """Run all stress tests"""
        print(f"\n{'#' * 60}")
        print(f"# RAINSTORM STRESS TEST SUITE")
        print(f"# Host: {self.host}:{self.port}")
        print(f"# Date: {datetime.now().isoformat()}")
        print(f"{'#' * 60}")

        self.results = []
        self.results.append(await self.test_connection_flood(connection_count))
        self.results.append(await self.test_message_throughput(throughput_duration))
        self.generate_report()

    def generate_report(self):
        """Generate and print test report"""
        print(f"\n{'=' * 60}")
        print("STRESS TEST RESULTS SUMMARY")
        print(f"{'=' * 60}")

        for result in self.results:
            print(f"\n--- {result.test_name.upper()} ---")
            print(f"Duration: {result.duration_seconds:.2f}s")
            print(f"Operations: {result.total_operations}")
            print(f"Throughput: {result.operations_per_second:.2f}/s")
            print(f"Success: {result.success_count}/{result.total_operations}")
            if result.error_count > 0:
                print(f"Errors: {result.error_count}")

            if result.latency_ms.get("avg", 0) > 0:
                print(
                    f"Latency - Avg: {result.latency_ms['avg']:.2f}ms, P95: {result.latency_ms['p95']:.2f}ms"
                )

        report = {
            "timestamp": datetime.now().isoformat(),
            "host": self.host,
            "port": self.port,
            "results": [
                {
                    "test_name": r.test_name,
                    "duration_seconds": r.duration_seconds,
                    "total_operations": r.total_operations,
                    "operations_per_second": r.operations_per_second,
                    "success_count": r.success_count,
                    "error_count": r.error_count,
                    "latency_ms": r.latency_ms,
                }
                for r in self.results
            ],
        }

        with open("stress_test_report.json", "w") as f:
            json.dump(report, f, indent=2)
        print(f"\nReport saved to: stress_test_report.json")


async def main():
    parser = argparse.ArgumentParser(description="Rainstorm Server Stress Tests")
    parser.add_argument("--host", default="localhost", help="Server host")
    parser.add_argument("--port", type=int, default=8765, help="Server port")
    parser.add_argument(
        "--test", choices=["connection", "throughput", "all"], default="all"
    )
    parser.add_argument("--count", type=int, default=100, help="Connection count")
    parser.add_argument(
        "--duration", type=int, default=30, help="Test duration in seconds"
    )

    args = parser.parse_args()
    suite = StressTestSuite(args.host, args.port)

    if args.test == "connection":
        result = await suite.test_connection_flood(args.count)
        suite.results = [result]
    elif args.test == "throughput":
        result = await suite.test_message_throughput(args.duration)
        suite.results = [result]
    else:
        await suite.run_all_tests(args.count, args.duration)

    if suite.results:
        suite.generate_report()


if __name__ == "__main__":
    asyncio.run(main())
