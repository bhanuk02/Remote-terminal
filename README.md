
# Remote Terminal - Full PTY Support with node-pty

A Node.js Express application that provides a complete web-based terminal with full PTY (pseudo-terminal) support using Microsoft's node-pty. Interactive programs like python3, node REPL, vim, and ssh work perfectly!

**🆕 Now available as a native Android app with custom terminal emulator!** See [ANDROID_APP.md](ANDROID_APP.md) for details.

## Features

- ✅ **Full PTY terminal** using Microsoft's node-pty
- ✅ **Secure login** with username/password authentication
- ✅ **Interactive programs work perfectly**: python3, node, vim, nano, ssh, htop, etc.
- ✅ **Persistent bash session** - Context maintained across commands
- ✅ Real-time bidirectional communication via WebSocket
- ✅ Command history with arrow key navigation (↑/↓)
- ✅ Ctrl+C and Ctrl+D support
- ✅ Terminal resize support
- ✅ Works with ALL CLI tools: Claude CLI, npm, git, docker, etc.
- ✅ Auto-reconnect on connection loss
- ✅ **Native Android app** - Access from your mobile device! 📱

## Platforms

- **Web**: Access via any modern browser
- **Android**: Native app with Material Design ([Learn more](ANDROID_APP.md))

## Installation

1. Install dependencies:
```bash
npm install
```

Note: `node-pty` requires native compilation. Ensure you have:
- **macOS**: Xcode Command Line Tools (`xcode-select --install`)
- **Linux**: `build-essential` package
- **Windows**: Visual Studio Build Tools

2. (Optional) Set up Claude AI API key:
```bash
cp .env.example .env
# Edit .env and add: ANTHROPIC_API_KEY=your_key_here
```

## Usage

1. Start the server:
```bash
npm start
```

2. Open browser: `http://localhost:3000`

3. Login with credentials:
   - **Username**: `admin`
   - **Password**: `secure123`

## What Works - Everything!

### Interactive Programs (Full PTY Support):
```bash
# Python REPL - works perfectly!
python3
>>> print("hello world")
>>> x = [1, 2, 3]
>>> for i in x:
...     print(i * 2)
>>> exit()

# Node REPL
node
> console.log("hello")
> let x = 10
> x * 2
> .exit

# Text editors
vim myfile.txt
nano test.sh

# Interactive SSH
ssh user@server

# System monitors
htop
top

# Any interactive tool!
```

### Regular Commands:
```bash
# Navigation (context persists!)
cd /var/log
ls -la
pwd

# Environment variables
export MY_VAR="hello"
echo $MY_VAR

# CLI Tools
claude "write hello world in python"
npm install
git status
docker ps
python3 script.py

# Pipes and redirection
ls -la | grep node
echo "test" > file.txt

# Background jobs
sleep 100 &
jobs
fg
```

## Keyboard Shortcuts
- **Enter**: Execute command
- **↑/↓**: Navigate command history
- **Ctrl+C**: Send interrupt signal (SIGINT)
- **Ctrl+D**: Send EOF

## Security

### Default Credentials
Change these in [`server.js`](server.js:24-25):
```javascript
const ADMIN_USERNAME = 'admin';
const ADMIN_PASSWORD = 'secure123';
```

### Security Warning
⚠️ This provides full terminal access:
- Use only in trusted environments
- Behind VPN/firewall
- Never expose to public internet
- Implement proper authentication for production

## Technical Details

### PTY Implementation
Uses Microsoft's **node-pty** for full pseudo-terminal support:
```javascript
const pty = require('node-pty');
const ptyProcess = pty.spawn(shell, [], {
    name: 'xterm-256color',
    cols: 80,
    rows: 30,
    cwd: homeDir,
    env: process.env
});
```

### Why node-pty?
- **Full PTY support** - All interactive programs work
- **Proper terminal emulation** - Handles control characters, colors, etc.
- **Industry standard** - Used by VS Code, Hyper, and other terminal apps
- **Cross-platform** - Works on Linux, macOS, and Windows

### Architecture
- **Backend**: Express + WebSocket (ws) + node-pty
- **Frontend**: Vanilla HTML/CSS/JavaScript with xterm.js-compatible styling
- **Session**: Express-session for authentication
- **Communication**: Real-time PTY stdin/stdout streaming

### How PTY Solves the Interactive Problem
Without PTY (using regular `spawn`):
- ❌ Python REPL hangs waiting for input
- ❌ vim/nano don't render properly
- ❌ No proper terminal control

With PTY (using `node-pty`):
- ✅ Full terminal emulation
- ✅ Interactive programs get proper TTY
- ✅ Terminal control characters work
- ✅ Just like a real terminal!

## Use Cases

- Remote server management
- Web-based development environment
- Running interactive CLI tools from browser
- Educational platforms (teach Python, etc.)
- DevOps dashboards
- Cloud IDE backends
- Quick terminal access without SSH setup

## Troubleshooting

### node-pty Installation Fails
Ensure build tools are installed:
```bash
# macOS
xcode-select --install

# Ubuntu/Debian
sudo apt-get install build-essential

# Windows
# Install Visual Studio Build Tools
```

### Terminal Not Responding
- Check if process is running: `ps aux | grep node`
- Check server logs
- Try refreshing browser
- Check WebSocket connection in browser console

## Project Structure

```
.
├── server.js           # Express server with node-pty
├── package.json        # Dependencies
├── .env.example        # Environment variables template
├── public/
│   ├── index.html      # Terminal interface
│   └── login.html      # Login page
└── README.md          # This file
```

## Dependencies

- `express` - Web server
- `ws` - WebSocket server
- `node-pty` - PTY (pseudo-terminal) support
- `express-session` - Session management
- `cookie-parser` - Cookie parsing
- `@anthropic-ai/sdk` - Claude AI integration (optional)
- `dotenv` - Environment variables

## License

ISC

## Credits

Built with [Microsoft's node-pty](https://github.com/microsoft/node-pty) for full terminal emulation.
