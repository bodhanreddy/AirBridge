using System;
using System.Collections.Generic;
using System.Linq;
using AirBridge.Net;

namespace AirBridge
{
    /// <summary>
    /// What the Transfers tab lists: the board drops a finished transfer after a few seconds, so this keeps what it showed,
    /// in memory, until AirBridge closes. Only reads the board.
    /// </summary>
    public static class TransferHistory
    {
        private const int Max = 50;
        private static readonly object Gate = new();
        private static readonly List<TransferView> Seen = new(); // newest first

        /// <summary>Raised on a timer thread.</summary>
        public static event Action? Changed;

        public static void Start(TransferBoard board) => board.Changed += () => Take(board.Snapshot());

        public static IReadOnlyList<TransferView> Items { get { lock (Gate) return Seen.ToList(); } }

        private static void Take(IReadOnlyList<TransferView> now)
        {
            lock (Gate)
            {
                foreach (var t in now)
                {
                    int i = Seen.FindIndex(x => x.Key == t.Key);
                    if (i < 0) Seen.Insert(0, t); else Seen[i] = t;
                }
                // Gone from the board while still "active" (ended and dropped between two reports): not running any more.
                Seen.RemoveAll(x => x.State == TransferState.Active && now.All(t => t.Key != x.Key));
                for (int i = Seen.Count - 1; i >= 0 && Seen.Count > Max; i--)
                    if (Seen[i].State != TransferState.Active) Seen.RemoveAt(i);
            }
            Changed?.Invoke();
        }
    }
}
