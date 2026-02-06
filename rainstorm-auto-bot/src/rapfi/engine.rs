use std::io::{BufRead, BufReader, Write};
use std::path::Path;
use std::process::{Child, ChildStdin, ChildStdout, Command, Stdio};
use tracing::warn;

pub struct RapfiEngine {
    child: Option<Child>,
    stdin: Option<ChildStdin>,
    stdout: Option<BufReader<ChildStdout>>,
    board_size: i32,
}

impl RapfiEngine {
    pub fn new(assets_dir: &Path, threads: usize, board_size: u8) -> Result<Self, std::io::Error> {
        let executable = assets_dir.join("pbrain-rapfi");
        let canonical_path = std::fs::canonicalize(&executable)?;

        let mut child = Command::new(canonical_path)
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .current_dir(assets_dir)
            .spawn()?;

        let stdin = child.stdin.take().unwrap();
        let stdout = child.stdout.take().map(BufReader::new).unwrap();

        let mut engine = Self {
            child: Some(child),
            stdin: Some(stdin),
            stdout: Some(stdout),
            board_size: board_size as i32,
        };

        engine.init(threads)?;
        Ok(engine)
    }

    fn init(&mut self, threads: usize) -> Result<(), std::io::Error> {
        self.send(&format!("INFO THREAD_NUM {}\n", threads))?;
        self.read_response()?;
        self.send(&format!("START {}\n", self.board_size))?;
        self.read_response()?;
        Ok(())
    }

    fn send(&mut self, cmd: &str) -> Result<(), std::io::Error> {
        if let Some(ref mut stdin) = self.stdin {
            stdin.write_all(cmd.as_bytes())?;
            stdin.flush()?;
        }
        Ok(())
    }

    fn read_line(&mut self) -> Result<String, std::io::Error> {
        if let Some(ref mut stdout) = self.stdout {
            let mut line = String::new();
            stdout.read_line(&mut line)?;
            Ok(line.trim().to_string())
        } else {
            Ok(String::new())
        }
    }

    fn read_response(&mut self) -> Result<String, std::io::Error> {
        self.read_line()
    }

    pub fn reset(&mut self) {
        let _ = self.send("RESTART\n");
        let _ = self.read_response();
    }

    pub fn make_move(&mut self, x: i32, y: i32, _color: u8) {
        let cmd = format!("TURN {},{}\n", x, y);
        let _ = self.send(&cmd);
        let _ = self.read_response();
    }

    pub fn undo(&mut self) {
        let _ = self.send("TAKEBACK\n");
        let _ = self.read_response();
    }

    pub fn search_best_move(
        &mut self,
        time_limit_ms: u64,
    ) -> Result<Option<(i32, i32)>, std::io::Error> {
        self.send(&format!("INFO TIMEOUT_TURN {}\n", time_limit_ms))?;
        self.read_response()?;
        self.send("BEGIN\n")?;
        let response = self.read_response()?;

        if response.is_empty() || response == "0,0" || response == ",," {
            return Ok(None);
        }

        let parts: Vec<&str> = response.split(',').collect();
        if parts.len() >= 2 {
            if let (Ok(x), Ok(y)) = (parts[0].parse::<i32>(), parts[1].parse::<i32>()) {
                if x >= 0 && x < self.board_size && y >= 0 && y < self.board_size {
                    return Ok(Some((x, y)));
                }
            }
        }

        Ok(None)
    }

    pub fn is_running(&self) -> bool {
        self.child.is_some()
    }
}

impl Drop for RapfiEngine {
    fn drop(&mut self) {
        if let Some(ref mut stdin) = self.stdin {
            let _ = stdin.write_all(b"END\n");
            let _ = stdin.flush();
        }
        if let Some(ref mut child) = self.child {
            let _ = child.kill();
            let _ = child.wait();
        }
    }
}
