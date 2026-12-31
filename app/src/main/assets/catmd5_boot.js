'use strict';
/**
 * CatVodOpen (猫源) Node bootstrap for AITV.
 * CatVodOpen bundles expect the host to inject globalThis.catServerFactory and
 * then call module.exports.start(). The bundle listens on an ephemeral port and
 * exposes /config plus /spider/{key}/3/{action}.
 */
const http = require('http');
const net = require('net');
const path = require('path');
const dns = require('dns');
const dgram = require('dgram');

// On x86_64 Android emulators with ARM translation (houdini), bionic's getaddrinfo()
// invokes dlopen("libc.so") from a libuv worker thread, which houdini rejects with
// "unexpected e_machine: 62" and aborts the Node process. Resolve DNS with a small
// pure-JS UDP client so http/https requests never enter getaddrinfo().
const origLookup = dns.lookup;
const DNS_SERVERS = (process.env.CATMD5_DNS || '223.5.5.5,114.114.114.114,8.8.8.8,1.1.1.1')
        .split(',').map(function (s) { return s.trim(); }).filter(Boolean);

function encodeDnsName(name) {
    const out = [];
    name.split('.').forEach(function (label) {
        if (!label) return;
        out.push(label.length);
        for (let i = 0; i < label.length; i++) out.push(label.charCodeAt(i));
    });
    out.push(0);
    return Buffer.from(out);
}

function parseDnsAnswer(buf, start, answerCount, questionCount) {
    let pos = start;
    for (let i = 0; i < questionCount; i++) {
        while (pos < buf.length && buf[pos] > 0) pos += 1 + buf[pos];
        pos += 5;
    }
    const ips = [];
    for (let i = 0; i < answerCount; i++) {
        if (pos >= buf.length) break;
        if (buf[pos] & 0xc0) pos += 2;
        else {
            while (pos < buf.length && buf[pos] > 0) pos += 1 + buf[pos];
            pos += 1;
        }
        if (pos + 10 > buf.length) break;
        const type = buf.readUInt16BE(pos);
        const cls = buf.readUInt16BE(pos + 2);
        const len = buf.readUInt16BE(pos + 8);
        pos += 10;
        if (type === 1 && cls === 1 && len === 4 && pos + 4 <= buf.length) {
            ips.push(buf[pos] + '.' + buf[pos + 1] + '.' + buf[pos + 2] + '.' + buf[pos + 3]);
        }
        pos += len;
    }
    return ips;
}

function queryDns(name, server, timeoutMs, cb) {
    const sock = dgram.createSocket('udp4');
    const tx = Math.floor(Math.random() * 65535);
    const header = Buffer.from([tx >> 8, tx & 255, 0x01, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0]);
    const pkt = Buffer.concat([header, encodeDnsName(name), Buffer.from([0, 1, 0, 1])]);
    let done = false;
    const finish = function (err, ip) {
        if (done) return;
        done = true;
        clearTimeout(timer);
        try { sock.close(); } catch (_) {}
        cb(err, ip);
    };
    const timer = setTimeout(function () { finish(new Error('dns timeout ' + server)); }, timeoutMs);
    sock.on('message', function (msg) {
        if (msg.length < 12 || msg.readUInt16BE(0) !== tx) return;
        const ips = parseDnsAnswer(msg, 12, msg.readUInt16BE(6), msg.readUInt16BE(4));
        if (ips.length) finish(null, ips[0]);
        else finish(new Error('no A record ' + name));
    });
    sock.on('error', function (e) { finish(e); });
    try {
        sock.send(pkt, 53, server, function (err) { if (err) finish(err); });
    } catch (e) {
        finish(e);
    }
}

function pureLookup(hostname, options, cb) {
    if (typeof options === 'function') { cb = options; options = {}; }
    if (hostname === 'localhost' || hostname === '127.0.0.1') {
        return cb(null, options && options.all ? [{ address: '127.0.0.1', family: 4 }] : '127.0.0.1', 4);
    }
    if (/^\d+\.\d+\.\d+\.\d+$/.test(hostname)) {
        return cb(null, options && options.all ? [{ address: hostname, family: 4 }] : hostname, 4);
    }
    let idx = 0;
    const tryNext = function () {
        if (idx >= DNS_SERVERS.length) return origLookup(hostname, options, cb);
        queryDns(hostname, DNS_SERVERS[idx++], 2500, function (err, ip) {
            if (err) return tryNext();
            if (options && options.all) cb(null, [{ address: ip, family: 4 }]);
            else cb(null, ip, 4);
        });
    };
    tryNext();
}

if (process.env.CATMD5_PURE_DNS !== '0') {
    dns.lookup = pureLookup;
    if (dns.promises) {
        dns.promises.lookup = function (hostname, options) {
            return new Promise(function (resolve, reject) {
                pureLookup(hostname, options, function (err, address, family) {
                    if (err) reject(err);
                    else resolve(address);
                });
            });
        };
    }
    dns.lookupService = function (address, port, cb) {
        if (typeof cb === 'function') cb(null, address, '');
    };
    // undici / http.request / tls.connect hand a hostname straight to
    // net.Socket.connect(), which calls libuv getaddrinfo() without going through
    // dns.lookup. Pre-resolve there too so no native DNS call ever happens.
    const origSocketConnect = net.Socket.prototype.connect;
    net.Socket.prototype.connect = function () {
        const args = Array.prototype.slice.call(arguments);
        const self = this;
        let host = null;
        let isOptions = false;
        if (args.length >= 1 && args[0] && typeof args[0] === 'object') {
            host = args[0].host;
            isOptions = true;
        } else if (args.length >= 2 && typeof args[0] === 'number' && typeof args[1] === 'string') {
            host = args[1];
        }
        if (!host || host === 'localhost' || /^\d+\.\d+\.\d+\.\d+$/.test(host) || host.indexOf(':') >= 0) {
            return origSocketConnect.apply(this, args);
        }
        return pureLookup(host, {}, function (err, ip) {
            if (err) {
                self.emit('error', err);
                return;
            }
            if (isOptions) {
                const opts = Object.assign({}, args[0], { host: ip });
                if (!opts.servername) opts.servername = host;
                args[0] = opts;
            } else {
                args[1] = ip;
            }
            origSocketConnect.apply(self, args);
        });
    };
}

const script = process.argv[2];
if (!script) {
    console.error('CATMD5_ERR missing bundle path');
    process.exit(1);
}

let factoryUsed = false;

// CatPawOpen's messageToDart posts {action:"openInternalWebview",opt:{url}}
// to http://127.0.0.1:<catDartServerPort()>/msg. Provide a small host message
// listener so the app can open /website and other in-app config pages.
const origHttpCreateServer = http.createServer;
let msgPort = 0;
const msgServer = origHttpCreateServer(function (req, res) {
    let body = '';
    req.on('data', function (chunk) { body += chunk; });
    req.on('end', function () {
        try {
            const msg = JSON.parse(body || '{}');
            if (msg && msg.action === 'openInternalWebview' && msg.opt && msg.opt.url) {
                console.log('CATMD5_OPEN_URL=' + msg.opt.url);
            } else if (msg && msg.action === 'toast' && msg.opt && msg.opt.message) {
                console.log('CATMD5_TOAST=' + msg.opt.message);
            }
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end('{"ok":true}');
        } catch (e) {
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end('{}');
        }
    });
});
msgServer.listen(0, '127.0.0.1', function () {
    const addr = msgServer.address();
    if (addr && addr.port) {
        msgPort = addr.port;
        console.log('CATMD5_MSG_PORT=' + msgPort);
    }
});
globalThis.catDartServerPort = function () { return msgPort; };

// Some bundles (e.g. CatPawOpen) create their own http.Server via
// http.createServer instead of listening on the factory's server. Report every
// listening port so the host can probe /config on the right one.
function wrapCreatedServer(server) {
    if (!server || typeof server.listen !== 'function' || server.__catmd5Wrapped) return server;
    server.__catmd5Wrapped = true;
    server.on('listening', function () {
        const addr = server.address();
        if (addr && addr.port) console.log('CATMD5_PORT=' + addr.port);
    });
    return server;
}
http.createServer = function () {
    return wrapCreatedServer(origHttpCreateServer.apply(this, arguments));
};

globalThis.catServerFactory = function (handler) {
    factoryUsed = true;
    const server = http.createServer(function (req, res) {
        let out;
        try {
            out = handler(req, res);
        } catch (e) {
            console.error('CATMD5_HANDLE_ERR', e && (e.stack || e.message) || e);
            if (!res.writableEnded) {
                try { res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' }); res.end('{}'); } catch (_) {}
            }
            return;
        }
        if (out && typeof out.then === 'function') {
            out.catch(function (e) {
                console.error('CATMD5_HANDLE_ERR', e && (e.stack || e.message) || e);
                if (!res.writableEnded) {
                    try { res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' }); res.end('{}'); } catch (_) {}
                }
            });
        }
    });
    const reportPort = function () {
        const addr = server.address();
        if (addr && addr.port) console.log('CATMD5_PORT=' + addr.port);
    };
    const origListen = server.listen.bind(server);
    server.listen = function () {
        // Fastify calls listen(options) with a Promise instead of a callback;
        // listening on the event covers both styles and port-retry cycles.
        server.on('listening', reportPort);
        return origListen.apply(server, arguments);
    };
    return server;
};

let mod;
try {
    mod = require(path.resolve(script));
} catch (e) {
    console.error('CATMD5_ERR load bundle: ' + (e && (e.stack || e.message) || e));
    process.exit(1);
}

Promise.resolve(typeof mod.start === 'function' ? mod.start() : null).then(function () {
    if (!factoryUsed) console.error('CATMD5_ERR bundle did not use catServerFactory');
}).catch(function (e) {
    console.error('CATMD5_ERR start: ' + (e && (e.stack || e.message) || e));
    process.exitCode = 1;
});
