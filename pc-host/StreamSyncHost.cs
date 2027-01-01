using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows.Forms;
using System.Media;

namespace StreamSyncHost
{
    static class Program
    {
        [STAThread]
        static void Main(string[] args)
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            int port = 45454;
            if (args != null && args.Length > 0)
            {
                int parsed;
                if (int.TryParse(args[0], out parsed) && parsed >= 1 && parsed <= 65535)
                {
                    port = parsed;
                }
            }
            Application.Run(new MainForm(port));
        }
    }

    public class MainForm : Form
    {
        private readonly int _port;
        private readonly string _localIp;
        private readonly JavaScriptSerializer _json = new JavaScriptSerializer();

        private TcpListener _listener;
        private TcpClient _activeClient;
        private StreamWriter _activeWriter;
        private readonly object _writerLock = new object();
        private volatile bool _running;
        private Thread _serverThread;
        private Thread _audioReceiveThread;

        private Label _statusDot;
        private Label _statusLabel;
        private Label _addressLabel;
        private TextBox _pairingCodeBox;
        private CheckBox _controlEnabledCheck;
        private CheckBox _audioEnabledCheck;
        private CheckBox _screenStreamCheck;
        private Panel _screenViewerPanel;
        private PictureBox _screenPictureBox;
        private ListBox _logList;
        private Button _toggleServerBtn;
        private Button _sendFileBtn;

        // Cyber Neon Dark Theme Palette
        private readonly Color _bgDark = Color.FromArgb(7, 11, 20);
        private readonly Color _cardDark = Color.FromArgb(15, 23, 42);
        private readonly Color _surfaceDark = Color.FromArgb(30, 41, 59);
        private readonly Color _borderDark = Color.FromArgb(51, 65, 85);
        private readonly Color _neonCyan = Color.FromArgb(6, 182, 212);
        private readonly Color _neonPink = Color.FromArgb(236, 72, 153);
        private readonly Color _neonGreen = Color.FromArgb(16, 185, 129);
        private readonly Color _neonAmber = Color.FromArgb(245, 158, 11);
        private readonly Color _textPrimary = Color.FromArgb(248, 250, 252);
        private readonly Color _textMuted = Color.FromArgb(148, 163, 184);

        public MainForm(int port)
        {
            _port = port;
            _localIp = GetLocalIpv4Address();
            InitializeUi();
            StartServer();
        }

        private void InitializeUi()
        {
            Text = "ScreenCast Studio Client · Cyber Neon Pro";
            Size = new Size(880, 720);
            MinimumSize = new Size(720, 600);
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = _bgDark;
            ForeColor = _textPrimary;
            Font = new Font("Segoe UI", 9.5f, FontStyle.Regular);

            // Header
            Panel header = new Panel
            {
                Dock = DockStyle.Top,
                Height = 80,
                BackColor = _cardDark,
                Padding = new Padding(20, 14, 20, 14)
            };
            Label title = new Label
            {
                Text = "SCREENCAST STUDIO CLIENT",
                Font = new Font("Segoe UI", 16f, FontStyle.Bold),
                ForeColor = _neonCyan,
                AutoSize = true,
                Location = new Point(20, 14)
            };
            Label subtitle = new Label
            {
                Text = "ESTUDIO DE ESCRITORIO · CONTROL, AUDIO, PANTALLA & ARCHIVOS",
                Font = new Font("Consolas", 8.5f, FontStyle.Bold),
                ForeColor = _neonPink,
                AutoSize = true,
                Location = new Point(22, 46)
            };
            _statusDot = new Label
            {
                Text = "●",
                Font = new Font("Segoe UI", 12f, FontStyle.Bold),
                ForeColor = _neonAmber,
                AutoSize = true,
                Location = new Point(620, 26)
            };
            _statusLabel = new Label
            {
                Text = "Esperando...",
                Font = new Font("Segoe UI", 9.5f, FontStyle.Bold),
                ForeColor = _neonAmber,
                AutoSize = true,
                Location = new Point(642, 28)
            };
            header.Controls.Add(title);
            header.Controls.Add(subtitle);
            header.Controls.Add(_statusDot);
            header.Controls.Add(_statusLabel);
            Controls.Add(header);

            // Split Container: Left Sidebar (Controls & Logs), Right Panel (Real-time Screen Stream Viewer)
            Splitter split = new Splitter { Dock = DockStyle.Left, Width = 6 };
            Panel sidebar = new Panel { Dock = DockStyle.Left, Width = 440, Padding = new Padding(16) };
            Panel rightPanel = new Panel { Dock = DockStyle.Fill, Padding = new Padding(16), BackColor = _bgDark };

            Controls.Add(rightPanel);
            Controls.Add(split);
            Controls.Add(sidebar);

            // --- SIDEBAR CONTENT ---
            // Connection Info Card
            Panel infoCard = CreateCard(0, 0, 408, 140);
            Label infoHeading = new Label
            {
                Text = "CONEXION LAN & PAREJA",
                Font = new Font("Consolas", 8.5f, FontStyle.Bold),
                ForeColor = _textMuted,
                AutoSize = true,
                Location = new Point(14, 12)
            };
            _addressLabel = new Label
            {
                Text = string.Format("PC: {0} | IP: {1}:{2}", Environment.MachineName, _localIp, _port),
                Font = new Font("Consolas", 9.5f, FontStyle.Bold),
                ForeColor = _textPrimary,
                AutoSize = true,
                Location = new Point(14, 34)
            };
            string qrPayload = string.Format("StreamSync:{0}:{1}:{2}", Environment.MachineName, _localIp, _port);
            _pairingCodeBox = new TextBox
            {
                Text = qrPayload,
                ReadOnly = true,
                BackColor = _surfaceDark,
                ForeColor = _neonCyan,
                BorderStyle = BorderStyle.FixedSingle,
                Font = new Font("Consolas", 9f, FontStyle.Regular),
                Location = new Point(14, 58),
                Size = new Size(300, 26)
            };
            Button copyBtn = CreateStyledButton("Copiar", 320, 56, 74, 28, _neonCyan, Color.FromArgb(8, 47, 73));
            copyBtn.Click += delegate
            {
                try { Clipboard.SetText(_pairingCodeBox.Text); AddLog("Payload copiado."); } catch { }
            };

            _sendFileBtn = CreateStyledButton("Enviar Archivo al Movil", 14, 94, 380, 32, _surfaceDark, _neonPink);
            _sendFileBtn.Click += delegate { SendFileToMobile(); };

            infoCard.Controls.Add(infoHeading);
            infoCard.Controls.Add(_addressLabel);
            infoCard.Controls.Add(_pairingCodeBox);
            infoCard.Controls.Add(copyBtn);
            infoCard.Controls.Add(_sendFileBtn);
            sidebar.Controls.Add(infoCard);

            // Config Card
            Panel configCard = CreateCard(0, 152, 408, 140);
            _controlEnabledCheck = new CheckBox
            {
                Text = "Control de raton y teclado desde movil",
                Checked = true,
                ForeColor = _textPrimary,
                Font = new Font("Segoe UI", 9f, FontStyle.Bold),
                AutoSize = true,
                Location = new Point(14, 12)
            };
            _audioEnabledCheck = new CheckBox
            {
                Text = "Reproducir audio sincronizado",
                Checked = true,
                ForeColor = _neonCyan,
                Font = new Font("Segoe UI", 9f, FontStyle.Bold),
                AutoSize = true,
                Location = new Point(14, 38)
            };
            _screenStreamCheck = new CheckBox
            {
                Text = "Recibir stream de pantalla en tiempo real",
                Checked = true,
                ForeColor = _neonGreen,
                Font = new Font("Segoe UI", 9f, FontStyle.Bold),
                AutoSize = true,
                Location = new Point(14, 64)
            };

            _toggleServerBtn = CreateStyledButton("Detener servidor", 14, 96, 380, 32, Color.FromArgb(76, 5, 25), Color.FromArgb(251, 113, 133));
            _toggleServerBtn.Click += delegate
            {
                if (_running) StopServer(); else StartServer();
            };

            configCard.Controls.Add(_controlEnabledCheck);
            configCard.Controls.Add(_audioEnabledCheck);
            configCard.Controls.Add(_screenStreamCheck);
            configCard.Controls.Add(_toggleServerBtn);
            sidebar.Controls.Add(configCard);

            // Logs Card
            Panel logCard = CreateCard(0, 304, 408, 300);
            Label logHeading = new Label
            {
                Text = "REGISTRO DE ESTUDIO",
                Font = new Font("Consolas", 8.5f, FontStyle.Bold),
                ForeColor = _textMuted,
                AutoSize = true,
                Location = new Point(14, 10)
            };
            Button clearBtn = CreateStyledButton("Limpiar", 328, 6, 66, 24, _surfaceDark, _textMuted);
            clearBtn.Font = new Font("Segoe UI", 8f, FontStyle.Bold);
            clearBtn.Click += delegate { _logList.Items.Clear(); };

            _logList = new ListBox
            {
                BackColor = _bgDark,
                ForeColor = _textPrimary,
                BorderStyle = BorderStyle.FixedSingle,
                Font = new Font("Consolas", 8.5f, FontStyle.Regular),
                Location = new Point(14, 36),
                Size = new Size(380, 250)
            };
            logCard.Controls.Add(logHeading);
            logCard.Controls.Add(clearBtn);
            logCard.Controls.Add(_logList);
            sidebar.Controls.Add(logCard);

            // --- RIGHT PANEL (SCREEN VIEWER) ---
            Panel viewerCard = CreateCard(0, 0, rightPanel.ClientSize.Width - 32, rightPanel.ClientSize.Height - 32);
            viewerCard.Dock = DockStyle.Fill;
            Label viewerLabel = new Label
            {
                Text = "PANTALLA EN TIEMPO REAL (ESPEJO MOVIL)",
                Font = new Font("Consolas", 9f, FontStyle.Bold),
                ForeColor = _neonGreen,
                AutoSize = true,
                Location = new Point(16, 14)
            };
            _screenPictureBox = new PictureBox
            {
                Location = new Point(16, 42),
                Size = new Size(viewerCard.Width - 32, viewerCard.Height - 58),
                Anchor = AnchorStyles.Top | AnchorStyles.Bottom | AnchorStyles.Left | AnchorStyles.Right,
                SizeMode = PictureBoxSizeMode.Zoom,
                BackColor = Color.Black
            };
            viewerCard.Controls.Add(viewerLabel);
            viewerCard.Controls.Add(_screenPictureBox);
            rightPanel.Controls.Add(viewerCard);

            viewerCard.Resize += delegate
            {
                _screenPictureBox.Size = new Size(viewerCard.Width - 32, viewerCard.Height - 58);
            };

            FormClosing += delegate { StopServer(); };
        }

        private Panel CreateCard(int x, int y, int width, int height)
        {
            Panel p = new Panel
            {
                Location = new Point(x, y),
                Size = new Size(width, height),
                BackColor = _cardDark
            };
            p.Paint += delegate(object sender, PaintEventArgs e)
            {
                using (Pen pen = new Pen(_borderDark, 1.2f))
                {
                    e.Graphics.DrawRectangle(pen, 0, 0, p.Width - 1, p.Height - 1);
                }
            };
            return p;
        }

        private Button CreateStyledButton(string text, int x, int y, int width, int height, Color bg, Color fg)
        {
            Button btn = new Button
            {
                Text = text,
                Location = new Point(x, y),
                Size = new Size(width, height),
                FlatStyle = FlatStyle.Flat,
                BackColor = bg,
                ForeColor = fg,
                Font = new Font("Segoe UI", 9f, FontStyle.Bold),
                Cursor = Cursors.Hand
            };
            btn.FlatAppearance.BorderColor = _borderDark;
            btn.FlatAppearance.BorderSize = 1;
            return btn;
        }

        private void StartServer()
        {
            if (_running) return;
            try
            {
                _listener = new TcpListener(IPAddress.Any, _port);
                _listener.Start();
                _running = true;
                UpdateStatus("Escuchando...", _neonAmber);
                if (_toggleServerBtn != null) _toggleServerBtn.Text = "Detener servidor";
                AddLog(string.Format("Screencast Studio Client escuchando en puerto {0}", _port));

                _serverThread = new Thread(AcceptLoop);
                _serverThread.IsBackground = true;
                _serverThread.Start();
            }
            catch (Exception ex)
            {
                _running = false;
                UpdateStatus("Error puerto", _neonPink);
                AddLog("Error iniciando servidor: " + ex.Message);
            }
        }

        private void StopServer()
        {
            _running = false;
            try { if (_activeClient != null) _activeClient.Close(); } catch { }
            try { if (_listener != null) _listener.Stop(); } catch { }
            _activeClient = null;
            lock (_writerLock) { _activeWriter = null; }
            UpdateStatus("Detenido", _textMuted);
            if (_toggleServerBtn != null && !IsDisposed)
            {
                _toggleServerBtn.Text = "Iniciar servidor";
            }
            AddLog("Servidor detenido.");
        }

        private void AcceptLoop()
        {
            while (_running)
            {
                try
                {
                    TcpClient client = _listener.AcceptTcpClient();
                    client.NoDelay = true;
                    HandleClient(client);
                }
                catch (SocketException)
                {
                    if (!_running) break;
                }
                catch (Exception ex)
                {
                    if (_running) AddLog("Error aceptando conexion: " + ex.Message);
                }
            }
        }

        private void HandleClient(TcpClient client)
        {
            string remoteEndpoint = client.Client.RemoteEndPoint != null
                ? client.Client.RemoteEndPoint.ToString()
                : "Movil / TV Box";

            try { if (_activeClient != null) _activeClient.Close(); } catch { }
            _activeClient = client;

            UpdateStatus("Conectado", _neonGreen);
            AddLog("Conectado con: " + remoteEndpoint);

            try
            {
                NetworkStream stream = client.GetStream();

                // Start concurrent data stream reader (Audio, Screen frames, File payloads)
                Thread dataThread = new Thread(() => DataStreamReceiverLoop(stream, client));
                dataThread.IsBackground = true;
                dataThread.Start();

                using (StreamReader reader = new StreamReader(stream, Encoding.UTF8, false, 4096, true))
                using (StreamWriter writer = new StreamWriter(stream, new UTF8Encoding(false), 1024, true))
                {
                    writer.AutoFlush = true;
                    lock (_writerLock) { _activeWriter = writer; }

                    while (_running && client.Connected)
                    {
                        string line = reader.ReadLine();
                        if (line == null) break;
                        ProcessJsonCommand(line);
                    }
                }
            }
            catch (Exception ex)
            {
                if (_running) AddLog("Sesion cerrada: " + ex.Message);
            }
            finally
            {
                lock (_writerLock) { _activeWriter = null; }
                try { client.Close(); } catch { }
                if (_running)
                {
                    UpdateStatus("Escuchando...", _neonAmber);
                    AddLog("Desconectado: " + remoteEndpoint);
                }
            }
        }

        private void DataStreamReceiverLoop(NetworkStream stream, TcpClient client)
        {
            byte[] headerBuf = new byte[8]; // 4 bytes type indicator + 4 bytes length
            while (_running && client.Connected)
            {
                try
                {
                    int readTotal = 0;
                    while (readTotal < 8 && _running && client.Connected)
                    {
                        int r = stream.Read(headerBuf, readTotal, 8 - readTotal);
                        if (r <= 0) return;
                        readTotal += r;
                    }

                    int dataType = (headerBuf[0] << 24) | (headerBuf[1] << 16) | (headerBuf[2] << 8) | headerBuf[3];
                    int dataLen = (headerBuf[4] << 24) | (headerBuf[5] << 16) | (headerBuf[6] << 8) | headerBuf[7];

                    if (dataLen <= 0 || dataLen > 1024 * 1024 * 16) continue;

                    byte[] payload = new byte[dataLen];
                    int payloadRead = 0;
                    while (payloadRead < dataLen && _running && client.Connected)
                    {
                        int r = stream.Read(payload, payloadRead, dataLen - payloadRead);
                        if (r <= 0) return;
                        payloadRead += r;
                    }

                    if (dataType == 1) // Audio PCM chunk
                    {
                        if (IsAudioEnabled()) PlayPcmChunkAsWav(payload);
                    }
                    else if (dataType == 2) // JPEG Screen frame
                    {
                        if (IsScreenStreamEnabled())
                        {
                            DisplayScreenFrame(payload);
                        }
                    }
                    else if (dataType == 3) // Incoming File
                    {
                        SaveIncomingFile(payload);
                    }
                }
                catch
                {
                    break;
                }
            }
        }

        private void DisplayScreenFrame(byte[] jpgBytes)
        {
            try
            {
                using (MemoryStream ms = new MemoryStream(jpgBytes))
                {
                    Image img = Image.FromStream(ms);
                    if (_screenPictureBox != null && !IsDisposed)
                    {
                        if (InvokeRequired)
                        {
                            BeginInvoke(new Action(delegate {
                                Image old = _screenPictureBox.Image;
                                _screenPictureBox.Image = img;
                                if (old != null) old.Dispose();
                            }));
                        }
                        else
                        {
                            Image old = _screenPictureBox.Image;
                            _screenPictureBox.Image = img;
                            if (old != null) old.Dispose();
                        }
                    }
                }
            }
            catch
            {
                // Frame decode skip
            }
        }

        private void SaveIncomingFile(byte[] payload)
        {
            try
            {
                // Format: 4-byte name length + name UTF8 + file bytes
                if (payload.Length < 4) return;
                int nameLen = (payload[0] << 24) | (payload[1] << 16) | (payload[2] << 8) | payload[3];
                if (nameLen <= 0 || nameLen >= payload.Length - 4) return;

                string fileName = Encoding.UTF8.GetString(payload, 4, nameLen);
                int fileOffset = 4 + nameLen;
                int fileLen = payload.Length - fileOffset;

                string docs = Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
                string folder = Path.Combine(docs, "StreamSync_ReceivedFiles");
                Directory.CreateDirectory(folder);
                string outPath = Path.Combine(folder, fileName);

                File.WriteAllBytes(outPath, payload, fileOffset, fileLen);
                AddLog("Archivo recibido guardado en: " + outPath);
                MessageBox.Show("Archivo recibido guardado en Documentos/StreamSync_ReceivedFiles:\n" + fileName, "StreamSync File Transfer", MessageBoxButtons.OK, MessageBoxIcon.Information);
            }
            catch (Exception ex)
            {
                AddLog("Error recibiendo archivo: " + ex.Message);
            }
        }

        private void SendFileToMobile()
        {
            if (!_running || _activeWriter == null)
            {
                MessageBox.Show("No hay ningun dispositivo conectado por TCP.", "StreamSync", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }

            using (OpenFileDialog ofd = new OpenFileDialog())
            {
                ofd.Title = "Seleccionar archivo para enviar al movil";
                if (ofd.ShowDialog() == DialogResult.OK)
                {
                    try
                    {
                        byte[] fileBytes = File.ReadAllBytes(ofd.FileName);
                        string fileName = Path.GetFileName(ofd.FileName);
                        byte[] nameBytes = Encoding.UTF8.GetBytes(fileName);

                        // Build type 3 packet: [Type 3 (4B)] [TotalLen (4B)] [NameLen (4B)] [Name] [FileBytes]
                        int totalLen = 4 + nameBytes.Length + fileBytes.Length;
                        byte[] packet = new byte[8 + totalLen];

                        // Type 3
                        packet[0] = 0; packet[1] = 0; packet[2] = 0; packet[3] = 3;
                        // Length
                        packet[4] = (byte)(totalLen >> 24);
                        packet[5] = (byte)(totalLen >> 16);
                        packet[6] = (byte)(totalLen >> 8);
                        packet[7] = (byte)totalLen;

                        // NameLen
                        packet[8] = (byte)(nameBytes.Length >> 24);
                        packet[9] = (byte)(nameBytes.Length >> 16);
                        packet[10] = (byte)(nameBytes.Length >> 8);
                        packet[11] = (byte)nameBytes.Length;

                        Array.Copy(nameBytes, 0, packet, 12, nameBytes.Length);
                        Array.Copy(fileBytes, 0, packet, 12 + nameBytes.Length, fileBytes.Length);

                        lock (_writerLock)
                        {
                            if (_activeClient != null && _activeClient.Connected)
                            {
                                NetworkStream st = _activeClient.GetStream();
                                st.Write(packet, 0, packet.Length);
                                st.Flush();
                            }
                        }
                        AddLog("Archivo enviado al movil: " + fileName);
                        MessageBox.Show("Archivo enviado correctamente.", "StreamSync", MessageBoxButtons.OK, MessageBoxIcon.Information);
                    }
                    catch (Exception ex)
                    {
                        AddLog("Error enviando archivo: " + ex.Message);
                        MessageBox.Show("Error enviando archivo: " + ex.Message, "StreamSync", MessageBoxButtons.OK, MessageBoxIcon.Error);
                    }
                }
            }
        }

        private void PlayPcmChunkAsWav(byte[] pcmData)
        {
            try
            {
                using (MemoryStream ms = new MemoryStream())
                {
                    using (BinaryWriter bw = new BinaryWriter(ms))
                    {
                        bw.Write(Encoding.ASCII.GetBytes("RIFF"));
                        bw.Write(36 + pcmData.Length);
                        bw.Write(Encoding.ASCII.GetBytes("WAVE"));
                        bw.Write(Encoding.ASCII.GetBytes("fmt "));
                        bw.Write(16);
                        bw.Write((ushort)1);
                        bw.Write((ushort)1);
                        bw.Write(44100);
                        bw.Write(44100 * 2);
                        bw.Write((ushort)2);
                        bw.Write((ushort)16);
                        bw.Write(Encoding.ASCII.GetBytes("data"));
                        bw.Write(pcmData.Length);
                        bw.Write(pcmData);
                    }
                    ms.Seek(0, SeekOrigin.Begin);
                    using (SoundPlayer player = new SoundPlayer(ms))
                    {
                        player.PlaySync();
                    }
                }
            }
            catch
            {
            }
        }

        private void ProcessJsonCommand(string rawJson)
        {
            if (string.IsNullOrWhiteSpace(rawJson) || rawJson.Length > 4096) return;
            Dictionary<string, object> dict;
            try
            {
                dict = _json.Deserialize<Dictionary<string, object>>(rawJson);
            }
            catch
            {
                return;
            }
            if (dict == null || !dict.ContainsKey("type")) return;

            string type = Convert.ToString(dict["type"]);
            if (type == "PING")
            {
                long ts = GetLong(dict, "ts", 0);
                SendJson(string.Format("{{\"type\":\"PONG\",\"ts\":{0}}}", ts));
                return;
            }

            if (!IsControlEnabled()) return;

            if (type == "TOUCH_MOVE")
            {
                double nx = Clamp(GetDouble(dict, "nx", 0.5), 0.0, 1.0);
                double ny = Clamp(GetDouble(dict, "ny", 0.5), 0.0, 1.0);
                Rectangle screen = SystemInformation.VirtualScreen;
                int x = screen.Left + (int)Math.Round(nx * screen.Width);
                int y = screen.Top + (int)Math.Round(ny * screen.Height);
                NativeInput.SetCursorPos(x, y);
            }
            else if (type == "TAP")
            {
                MoveCursorIfPresent(dict);
                NativeInput.LeftClick();
                AddLog("TAP (clic izq)");
            }
            else if (type == "DOUBLE_TAP")
            {
                MoveCursorIfPresent(dict);
                NativeInput.LeftClick();
                Thread.Sleep(50);
                NativeInput.LeftClick();
                AddLog("DOUBLE_TAP");
            }
            else if (type == "RIGHT_CLICK")
            {
                MoveCursorIfPresent(dict);
                NativeInput.RightClick();
                AddLog("RIGHT_CLICK");
            }
            else if (type == "SCROLL")
            {
                double dy = GetDouble(dict, "dy", 0.0);
                int wheelDelta = (int)Math.Round(-dy * 4.0);
                if (wheelDelta != 0) NativeInput.Scroll(wheelDelta);
            }
            else if (type == "TEXT")
            {
                string text = dict.ContainsKey("text") ? Convert.ToString(dict["text"]) : "";
                if (!string.IsNullOrEmpty(text))
                {
                    NativeInput.SendUnicodeText(text);
                    AddLog("TEXT: \"" + (text.Length > 20 ? text.Substring(0, 20) : text) + "\"");
                }
            }
            else if (type == "KEY")
            {
                string key = dict.ContainsKey("key") ? Convert.ToString(dict["key"]) : "";
                DispatchShortcut(key);
                AddLog("KEY: " + key);
            }
            else if (type == "NAV")
            {
                string action = dict.ContainsKey("action") ? Convert.ToString(dict["action"]) : "";
                DispatchNav(action);
                AddLog("NAV: " + action);
            }
            else if (type == "MEDIA")
            {
                string action = dict.ContainsKey("action") ? Convert.ToString(dict["action"]) : "";
                DispatchMedia(action);
                AddLog("MEDIA: " + action);
            }
        }

        private void MoveCursorIfPresent(Dictionary<string, object> dict)
        {
            if (dict.ContainsKey("nx") && dict.ContainsKey("ny"))
            {
                double nx = Clamp(GetDouble(dict, "nx", 0.5), 0.0, 1.0);
                double ny = Clamp(GetDouble(dict, "ny", 0.5), 0.0, 1.0);
                Rectangle screen = SystemInformation.VirtualScreen;
                int x = screen.Left + (int)Math.Round(nx * screen.Width);
                int y = screen.Top + (int)Math.Round(ny * screen.Height);
                NativeInput.SetCursorPos(x, y);
            }
        }

        private void DispatchShortcut(string key)
        {
            string upper = (key ?? "").ToUpperInvariant();
            switch (upper)
            {
                case "ENTER": NativeInput.PressKey(0x0D); break;
                case "BACKSPACE": NativeInput.PressKey(0x08); break;
                case "SPACE": NativeInput.PressKey(0x20); break;
                case "TAB": NativeInput.PressKey(0x09); break;
                case "ESC": NativeInput.PressKey(0x1B); break;
                case "F5": NativeInput.PressKey(0x74); break;
                case "CTRL+C": NativeInput.PressCombo(0x11, 0x43); break;
                case "CTRL+V": NativeInput.PressCombo(0x11, 0x56); break;
                case "CTRL+A": NativeInput.PressCombo(0x11, 0x41); break;
                case "ALT+TAB": NativeInput.PressCombo(0x12, 0x09); break;
            }
        }

        private void DispatchNav(string action)
        {
            string upper = (action ?? "").ToUpperInvariant();
            switch (upper)
            {
                case "BACK": NativeInput.PressCombo(0x12, 0x25); break;
                case "HOME": NativeInput.PressCombo(0x5B, 0x44); break;
                case "MENU": NativeInput.PressCombo(0x12, 0x09); break;
                case "DPAD_UP": NativeInput.PressKey(0x26); break;
                case "DPAD_DOWN": NativeInput.PressKey(0x28); break;
                case "DPAD_LEFT": NativeInput.PressKey(0x25); break;
                case "DPAD_RIGHT": NativeInput.PressKey(0x27); break;
                case "DPAD_OK": NativeInput.PressKey(0x0D); break;
            }
        }

        private void DispatchMedia(string action)
        {
            string upper = (action ?? "").ToUpperInvariant();
            switch (upper)
            {
                case "PLAY_PAUSE": NativeInput.PressKey(0xB3); break;
                case "NEXT": NativeInput.PressKey(0xB0); break;
                case "PREV": NativeInput.PressKey(0xB1); break;
                case "MUTE": NativeInput.PressKey(0xAD); break;
                case "VOL_DOWN": NativeInput.PressKey(0xAE); break;
                case "VOL_UP": NativeInput.PressKey(0xAF); break;
            }
        }

        private void SendJson(string payload)
        {
            lock (_writerLock)
            {
                if (_activeWriter != null)
                {
                    try { _activeWriter.WriteLine(payload); } catch { }
                }
            }
        }

        private bool IsControlEnabled()
        {
            if (IsDisposed) return false;
            if (InvokeRequired)
            {
                try { return (bool)Invoke(new Func<bool>(delegate { return _controlEnabledCheck.Checked; })); }
                catch { return false; }
            }
            return _controlEnabledCheck.Checked;
        }

        private bool IsAudioEnabled()
        {
            if (IsDisposed) return false;
            if (InvokeRequired)
            {
                try { return (bool)Invoke(new Func<bool>(delegate { return _audioEnabledCheck.Checked; })); }
                catch { return false; }
            }
            return _audioEnabledCheck.Checked;
        }

        private bool IsScreenStreamEnabled()
        {
            if (IsDisposed) return false;
            if (InvokeRequired)
            {
                try { return (bool)Invoke(new Func<bool>(delegate { return _screenStreamCheck.Checked; })); }
                catch { return false; }
            }
            return _screenStreamCheck.Checked;
        }

        private void UpdateStatus(string text, Color color)
        {
            if (IsDisposed) return;
            if (InvokeRequired)
            {
                try { BeginInvoke(new Action(delegate { UpdateStatus(text, color); })); } catch { }
                return;
            }
            _statusLabel.Text = text;
            _statusLabel.ForeColor = color;
            _statusDot.ForeColor = color;
        }

        private void AddLog(string message)
        {
            if (IsDisposed) return;
            if (InvokeRequired)
            {
                try { BeginInvoke(new Action(delegate { AddLog(message); })); } catch { }
                return;
            }
            string line = string.Format("[{0}] {1}", DateTime.Now.ToString("HH:mm:ss"), message);
            _logList.Items.Insert(0, line);
            while (_logList.Items.Count > 100)
            {
                _logList.Items.RemoveAt(_logList.Items.Count - 1);
            }
        }

        private static double GetDouble(Dictionary<string, object> dict, string key, double fallback)
        {
            if (!dict.ContainsKey(key) || dict[key] == null) return fallback;
            try { return Convert.ToDouble(dict[key]); } catch { return fallback; }
        }

        private static long GetLong(Dictionary<string, object> dict, string key, long fallback)
        {
            if (!dict.ContainsKey(key) || dict[key] == null) return fallback;
            try { return Convert.ToInt64(dict[key]); } catch { return fallback; }
        }

        private static double Clamp(double value, double min, double max)
        {
            if (value < min) return min;
            if (value > max) return max;
            return value;
        }

        private static string GetLocalIpv4Address()
        {
            try
            {
                string fallback = "127.0.0.1";
                foreach (NetworkInterface ni in NetworkInterface.GetAllNetworkInterfaces())
                {
                    if (ni.OperationalStatus != OperationalStatus.Up || ni.NetworkInterfaceType == NetworkInterfaceType.Loopback)
                        continue;
                    foreach (UnicastIPAddressInformation ip in ni.GetIPProperties().UnicastAddresses)
                    {
                        if (ip.Address.AddressFamily == AddressFamily.InterNetwork && !IPAddress.IsLoopback(ip.Address))
                        {
                            string s = ip.Address.ToString();
                            if (s.StartsWith("169.254.")) continue;
                            if (ni.NetworkInterfaceType == NetworkInterfaceType.Wireless80211 ||
                                ni.NetworkInterfaceType == NetworkInterfaceType.Ethernet)
                            {
                                return s;
                            }
                            fallback = s;
                        }
                    }
                }
                return fallback;
            }
            catch
            {
                return "127.0.0.1";
            }
        }
    }

    static class NativeInput
    {
        private const int INPUT_KEYBOARD = 1;
        private const uint KEYEVENTF_KEYUP = 0x0002;
        private const uint KEYEVENTF_UNICODE = 0x0004;

        private const uint MOUSEEVENTF_LEFTDOWN = 0x0002;
        private const uint MOUSEEVENTF_LEFTUP = 0x0004;
        private const uint MOUSEEVENTF_RIGHTDOWN = 0x0008;
        private const uint MOUSEEVENTF_RIGHTUP = 0x0010;
        private const uint MOUSEEVENTF_WHEEL = 0x0800;

        [DllImport("user32.dll")]
        public static extern bool SetCursorPos(int X, int Y);

        [DllImport("user32.dll")]
        private static extern void mouse_event(uint dwFlags, int dx, int dy, int dwData, UIntPtr dwExtraInfo);

        [DllImport("user32.dll")]
        private static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);

        [DllImport("user32.dll", SetLastError = true)]
        private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

        [StructLayout(LayoutKind.Sequential)]
        private struct INPUT
        {
            public int type;
            public InputUnion U;
        }

        [StructLayout(LayoutKind.Explicit)]
        private struct InputUnion
        {
            [FieldOffset(0)] public MOUSEINPUT mi;
            [FieldOffset(0)] public KEYBDINPUT ki;
            [FieldOffset(0)] public HARDWAREINPUT hi;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct MOUSEINPUT
        {
            public int dx;
            public int dy;
            public uint mouseData;
            public uint dwFlags;
            public uint time;
            public UIntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct KEYBDINPUT
        {
            public ushort wVk;
            public ushort wScan;
            public uint dwFlags;
            public uint time;
            public UIntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct HARDWAREINPUT
        {
            public uint uMsg;
            public ushort wParamL;
            public ushort wParamH;
        }

        public static void LeftClick()
        {
            mouse_event(MOUSEEVENTF_LEFTDOWN, 0, 0, 0, UIntPtr.Zero);
            mouse_event(MOUSEEVENTF_LEFTUP, 0, 0, 0, UIntPtr.Zero);
        }

        public static void RightClick()
        {
            mouse_event(MOUSEEVENTF_RIGHTDOWN, 0, 0, 0, UIntPtr.Zero);
            mouse_event(MOUSEEVENTF_RIGHTUP, 0, 0, 0, UIntPtr.Zero);
        }

        public static void Scroll(int delta)
        {
            mouse_event(MOUSEEVENTF_WHEEL, 0, 0, delta, UIntPtr.Zero);
        }

        public static void PressKey(byte vk)
        {
            keybd_event(vk, 0, 0, UIntPtr.Zero);
            keybd_event(vk, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
        }

        public static void PressCombo(byte modifierVk, byte keyVk)
        {
            keybd_event(modifierVk, 0, 0, UIntPtr.Zero);
            keybd_event(keyVk, 0, 0, UIntPtr.Zero);
            keybd_event(keyVk, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
            keybd_event(modifierVk, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
        }

        public static void SendUnicodeText(string text)
        {
            List<INPUT> inputs = new List<INPUT>();
            foreach (char ch in text)
            {
                INPUT down = new INPUT();
                down.type = INPUT_KEYBOARD;
                down.U.ki.wVk = 0;
                down.U.ki.wScan = ch;
                down.U.ki.dwFlags = KEYEVENTF_UNICODE;
                inputs.Add(down);

                INPUT up = new INPUT();
                up.type = INPUT_KEYBOARD;
                up.U.ki.wVk = 0;
                up.U.ki.wScan = ch;
                up.U.ki.dwFlags = KEYEVENTF_UNICODE | KEYEVENTF_KEYUP;
                inputs.Add(up);
            }
            if (inputs.Count > 0)
            {
                SendInput((uint)inputs.Count, inputs.ToArray(), Marshal.SizeOf(typeof(INPUT)));
            }
        }
    }
}
