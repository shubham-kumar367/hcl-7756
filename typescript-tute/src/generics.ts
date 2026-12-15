// A generic function works with arrays of different types.
function getFirstItem<T>(arr: T[]): T | undefined {
  return arr[0];
}

const words = ["abc", "pqr", "mno"];
console.log(getFirstItem(words));

const numbers = [10, 20, 30, 40, 50];
console.log(getFirstItem(numbers));

// An interface describes the shape of an object.
interface User {
  id: number;
  name: string;
  email: string;
}

// The generic type T lets this response hold different kinds of data.
interface APIResponse<T> {
  success: boolean;
  data: T;
  message?: string;
}

// This generic helper creates a typed API response for any data type.
function createAPIResponse<T>(data: T): APIResponse<T> {
  return {
    success: true,
    data,
  };
}

const user: User = {
  id: 1,
  name: "Aman",
  email: "aman@example.com",
};

const userResponse: APIResponse<User> = createAPIResponse(user);
const usersResponse: APIResponse<User[]> = createAPIResponse([user]);

console.log(userResponse.data.name);
console.log(usersResponse.data.length);
