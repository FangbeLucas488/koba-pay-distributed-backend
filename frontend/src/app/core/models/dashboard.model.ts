import { Transaction } from '@/core/models/transaction.model';
import { User } from '@/core/models/user.model';

export interface DailyActivity {
  /** ISO-8601 date (yyyy-MM-dd). */
  date: string;
  depositTotal: number;
  withdrawalTotal: number;
}

export interface DashboardOverview {
  totalUsers: number;
  totalWallets: number;
  totalBalance: number;
  totalTransactions: number;
  /** Seven last days, oldest first. */
  weeklyActivity: DailyActivity[];
  recentUsers: User[];
  recentTransactions: Transaction[];
}
