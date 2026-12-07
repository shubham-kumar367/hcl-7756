// Matched to your entities.
export const EMPLOYEE_FIELDS = [
  { name: 'name', label: 'Full name', type: 'text', required: true },
  { name: 'email', label: 'Email', type: 'email', required: true },
  { name: 'department', label: 'Department', type: 'text' },
];

export const SALARY_FIELDS = [
  { name: 'basicSalary', label: 'Basic salary', type: 'number', required: true },
  { name: 'hra', label: 'HRA', type: 'number' },
  { name: 'otherAllowance', label: 'Other allowance', type: 'number' },
  { name: 'pf', label: 'PF', type: 'number' },
  { name: 'esi', label: 'ESI', type: 'number' },
];
