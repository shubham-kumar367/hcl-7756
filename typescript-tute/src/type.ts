// Data types

let uname: string | null = "Shubham";
uname = null;

const getSavedUser = () => null;

let uname2:string | null = getSavedUser();

// if(uname2 !== null ) 
//     uname2?.toUpperCase()

// user2?.type?.name.length()

const users = ["A", "B"];
// const user = users.find((name) => name === "C");

// console.log(user);

const user: string | undefined = users.find((name) => name === "C");
console.log(user);

let someValue:any = "hello"
console.log(someValue.toUpperCase())
console.log(someValue.notRealValue())
console.log(someValue.foo.bar.car())



