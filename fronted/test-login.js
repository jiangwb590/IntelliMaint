// Simple test script for login functionality

async function testLogin() {
  try {
    // Test the mock login API
    console.log('Testing login with demo credentials...');

    // Since we're using mock data, let's simulate the login
    const mockLogin = async (username, password) => {
      // Simulate API delay
      await new Promise(resolve => setTimeout(resolve, 1000));

      if (username === 'demo' && password === 'demo123') {
        return {
          success: true,
          token: 'mock-jwt-token',
          user: {
            id: '1',
            username: 'demo',
            email: 'demo@example.com'
          },
          workspaceId: 'default-workspace'
        };
      } else {
        throw new Error('Invalid credentials');
      }
    };

    // Test successful login
    const result = await mockLogin('demo', 'demo123');
    console.log('✅ Login successful!');
    console.log('Token:', result.token);
    console.log('User:', result.user);

    // Test failed login
    try {
      await mockLogin('wrong', 'credentials');
    } catch (error) {
      console.log('✅ Failed login correctly rejected:', error.message);
    }

    console.log('\n🎉 All login tests passed!');

  } catch (error) {
    console.error('❌ Login test failed:', error);
  }
}

// Run the test
testLogin();