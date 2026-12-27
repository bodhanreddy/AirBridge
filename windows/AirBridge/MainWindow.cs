using System.Windows;

namespace AirBridge
{
    /// <summary>
    /// AirBridge's one window (tray icon, Start menu): <see cref="HomeView"/> in a resizable window. Built when asked for,
    /// released when closed.
    /// </summary>
    public sealed class MainWindow : Window
    {
        public MainWindow()
        {
            Title = "AirBridge";
            MinWidth = 880;
            MinHeight = 560;
            UiKit.Standard(this, 1080, 720);
            UiKit.TitleBar(this);
            var content = new HomeView();
            Content = content;
            Closed += (_, _) => { content.Detach(); UiKit.TrimMemory(force: true); };
        }
    }
}
