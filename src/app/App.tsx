import styles from './App.module.css'

// 初始化阶段的占位入口：只用于验证设计令牌与构建链路，正式首页在后续阶段实现。
function App() {
  return (
    <main className={styles.shell}>
      <p className={styles.eyebrow}>Shiguang</p>
      <h1 className={styles.title}>拾光</h1>
      <p className={styles.motto}>收藏此刻，也遇见新的自己。</p>
    </main>
  )
}

export default App
