from http.server import BaseHTTPRequestHandler, HTTPServer
import subprocess
import urllib.parse

HOST = "0.0.0.0"
PORT = 5001

class Server(BaseHTTPRequestHandler):

    def do_GET(self):
        html = b"""
        <html>
        <body>

        <form method="POST">
            <input name="cmd">
            <button>Run</button>
        </form>

        </body>
        </html>
        """

        self.send_response(200)
        self.send_header("Content-type", "text/html")
        self.end_headers()
        self.wfile.write(html)

    def do_POST(self):
        length = int(self.headers["Content-Length"])
        data = self.rfile.read(length).decode()

        cmd = urllib.parse.parse_qs(data)["cmd"][0]

        result = subprocess.getoutput(cmd)

        html = f"""
        <html>
        <body>

        <form method="POST">
            <input name="cmd">
            <button>Run</button>
        </form>

        <pre>{result}</pre>

        </body>
        </html>
        """

        self.send_response(200)
        self.send_header("Content-type", "text/html")
        self.end_headers()
        self.wfile.write(html.encode())

HTTPServer((HOST, PORT), Server).serve_forever()