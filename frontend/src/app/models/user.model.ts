export enum UserRole {
  CLIENT = 'CLIENT',
  SELLER = 'SELLER'
}

// export enum UserRole {
//   CLIENT = 'client',
//   SELLER = 'seller',
//   ADMIN = 'admin'
// }

export interface User {
  id: string;
  name: string;
  email: string;
  password?: string;
  role: UserRole;
  avatar: string;
  accessToken?: string;
}
