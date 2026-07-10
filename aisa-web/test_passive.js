const http = require('http');

const sessionId = 'entrevista-trujillo-2026';
const apiKey = 'aiva-secret-api-key-2026';

console.log('Logging in to get JWT token...');

const authData = JSON.stringify({
  apiKey: apiKey,
  origen: 'web'
});

const loginReq = http.request({
  hostname: '127.0.0.1',
  port: 8082,
  path: '/api/auth/token',
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Content-Length': authData.length
  }
}, (res) => {
  let body = '';
  res.on('data', (d) => body += d);
  res.on('end', () => {
    console.log(`Login status: ${res.statusCode}`);
    if (res.statusCode !== 200) {
      console.error('Failed to log in:', body);
      return;
    }
    
    const tokenObj = JSON.parse(body);
    const token = tokenObj.token;
    console.log('JWT Token obtained successfully!');
    
    connectPassiveStream(token);
  });
});

loginReq.on('error', (e) => {
  console.error(`Login error: ${e.message}`);
});

loginReq.write(authData);
loginReq.end();

function connectPassiveStream(token) {
  const url = `http://localhost:8082/api/interview/stream/${sessionId}`;
  console.log(`Connecting to passive stream with JWT: ${url}...`);

  const req = http.get(url, {
    headers: {
      'Accept': 'text/event-stream',
      'Authorization': `Bearer ${token}`
    }
  }, (res) => {
    console.log(`STREAM STATUS: ${res.statusCode}`);
    console.log(`STREAM HEADERS: ${JSON.stringify(res.headers)}`);
    
    res.setEncoding('utf8');
    res.on('data', (chunk) => {
      console.log(`STREAM CHUNK:\n${chunk}`);
    });
    
    res.on('end', () => {
      console.log('Stream ended.');
    });
  });

  req.on('error', (e) => {
    console.error(`Stream error: ${e.message}`);
  });
}
