// 测试创建应用请求
const axios = require('axios');

async function test() {
  try {
    const loginRes = await axios.post('http://localhost:8080/api/v1/auth/login', {
      username: 'admin',
      password: 'admin12345'
    });
    const token = loginRes.data.data.token;
    console.log('Token:', token.substring(0, 30) + '...');

    const workspaceRes = await axios.get('http://localhost:8080/api/v1/workspaces', {
      headers: { 'Authorization': `Bearer ${token}` }
    });
    const workspaceId = workspaceRes.data.data[0].id;
    console.log('Workspace ID:', workspaceId);

    const createRes = await axios.post('http://localhost:8080/api/v1/apps', {
      name: '测试应用',
      description: '测试描述',
      category: 'chat',
      workspaceId: workspaceId
    }, {
      headers: {
        'Authorization': `Bearer ${token}`,
        'X-User-Id': loginRes.data.data.user.id,
        'Content-Type': 'application/json'
      }
    });
    console.log('Create app response:', createRes.data);
  } catch (error) {
    console.error('Error:', error.response?.data || error.message);
  }
}

test();
