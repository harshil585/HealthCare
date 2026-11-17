import { useState, useEffect } from 'react';
import { Bell, RefreshCw, X } from 'lucide-react';

const mockAlerts = [
  "📢 System Notification: Scheduled consultations and appointment slots updated.",
  "✨ Dr. Carter is available for virtual consultation check-ins.",
  "💳 Payment gateway integration is running in simulated demo mode.",
  "⚡ Reminder: Ensure a stable high-speed internet connection for upcoming Jitsi video calls."
];

const AlertsBanner = () => {
  const [alertIndex, setAlertIndex] = useState(0);
  const [isVisible, setIsVisible] = useState(true);
  const [isUpdating, setIsUpdating] = useState(false);

  useEffect(() => {
    const interval = setInterval(() => {
      setIsUpdating(true);
      setTimeout(() => {
        setAlertIndex((prev) => (prev + 1) % mockAlerts.length);
        setIsUpdating(false);
      }, 300);
    }, 12000);

    return () => clearInterval(interval);
  }, []);

  if (!isVisible) return null;

  return (
    <div className="bg-gradient-to-r from-blue-500/10 via-indigo-500/5 to-blue-500/10 dark:from-blue-500/5 dark:via-indigo-500/5 dark:to-transparent border border-blue-500/20 rounded-xl px-4 py-3 flex items-center justify-between gap-3 shadow-sm animate-in fade-in duration-300">
      <div className="flex items-center gap-2.5 min-w-0">
        <div className="w-6 h-6 rounded-lg bg-blue-600 text-white flex items-center justify-center flex-shrink-0 animate-bounce" style={{ animationDuration: '3s' }}>
          <Bell size={14} />
        </div>
        <div className="flex items-center gap-2 min-w-0">
          <span className="text-[10px] font-bold text-blue-700 dark:text-blue-400 uppercase tracking-wider bg-blue-100 dark:bg-blue-950/50 px-1.5 py-0.5 rounded flex-shrink-0">
            System Alerts
          </span>
          <p className={`text-xs font-medium text-slate-800 dark:text-slate-200 truncate transition-opacity duration-300 ${isUpdating ? 'opacity-0' : 'opacity-100'}`}>
            {mockAlerts[alertIndex]}
          </p>
        </div>
      </div>

      <div className="flex items-center gap-1.5 flex-shrink-0">
        <button
          onClick={() => {
            setIsUpdating(true);
            setTimeout(() => {
              setAlertIndex((prev) => (prev + 1) % mockAlerts.length);
              setIsUpdating(false);
            }, 200);
          }}
          className="p-1 rounded hover:bg-blue-500/10 text-blue-600 dark:text-blue-400 transition-colors"
          title="Refresh alert notice"
        >
          <RefreshCw size={12} className={isUpdating ? 'animate-spin' : ''} />
        </button>
        <button
          onClick={() => setIsVisible(false)}
          className="p-1 rounded hover:bg-blue-500/10 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
          title="Dismiss banner"
        >
          <X size={14} />
        </button>
      </div>
    </div>
  );
};

export default AlertsBanner;
