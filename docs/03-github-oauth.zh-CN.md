# 获取 GitHub OAuth 认证凭证：分步教程

控制台的登录走 GitHub OAuth 2.0 的 web flow。它需要一组 **OAuth App 的 Client ID / Client
Secret**——这对值只能在 GitHub 网页后台创建，GitHub 没有提供「用 API/CLI 创建 OAuth App」的
接口。所以这一步必须在浏览器里完成，大约 3 分钟。

前提：你的 GitHub 账号能访问仓库设置；如果要用组织级应用，需要组织管理员权限。

---

## 第 1 步：打开 OAuth Apps 页面

个人账号：登录 GitHub 后访问

```
https://github.com/settings/developers
```

左侧选 **OAuth Apps** → 点 **New OAuth App**（组织级则到组织设置 → Developer settings →
OAuth Apps，按钮叫 **Register a new application**，效果一样）。

> 注意：不要选 **GitHub Apps**。GitHub App 有独立的安装/权限模型，本控制台用的是最经典的
> OAuth App（`https://github.com/login/oauth/authorize`）。

## 第 2 步：填四个字段

| 字段 | 填什么 | 说明 |
| --- | --- | --- |
| Application name | `Weaver-Girl 控制台`（随意） | 只影响 GitHub 授权页上显示的应用名 |
| Homepage URL | `https://weaver.myaigchub.cn` | 授权页上的「回到应用」链接 |
| Application description | 可留空 | |
| Authorization callback URL | `https://weaver.myaigchub.cn/api/auth/github/callback` | **必须逐字符一致**，见下方 |

回调地址的规则（GitHub 的校验很严格，差一个字符都会报
`redirect_uri_mismatch`）：

- 必须是 `https`（走 TLS 的反向代理后面也必须写外部可见的 https 地址）。
- 主机名是 `weaver.myaigchub.cn`，不带端口（外网走 443）。
- 路径固定为 `/api/auth/github/callback`，**没有**结尾斜杠。
- 以后若换域名，到这个页面改回调地址并同步控制台的 `CONSOLE_GITHUB_REDIRECT_URI`。

点 **Register application**。

## 第 3 步：复制 Client ID，生成 Client Secret

1. 注册后落在应用详情页，页面上方有一行 **Client ID**，形如
   `Ov23liA1b2C3d4E5f6G7H`（20 个字符左右）。点旁边的复制按钮。
2. 点 **Generate a new client secret**。GitHub 只会完整显示这一次——复制走，关掉页面就再也
   看不到。若弄丢，回来点 **Regenerate** 即可（旧的立即失效）。

这两个值就是「GitHub OAuth 认证的凭证」：Client ID 是公开的身份编号，Client Secret 是只在
你的服务器和 GitHub 之间使用的密钥。

> 这个仓库所在的组织是 `weaver-girl`。如果你在**组织**下创建 OAuth App，普通成员可能看不到
> Client Secret 的生成按钮，需要组织 owner 操作；个人账号下创建则没有这个限制。

## 第 4 步：把凭证写到部署上（二选一）

### 方式 A：交给 Claude / 在 landui 上执行一条命令（推荐）

在 landui-001 上有一个脚本，它会写入 `/opt/weaver-girl-console/deploy/.env`（0600，不进仓库）、
重启后端、并等到 `configured:true` 才返回：

```bash
ssh landui-001
sudo /opt/weaver-girl-console/deploy/set-github-oauth.sh <CLIENT_ID> <CLIENT_SECRET> cc11001100
```

第三个参数是允许登录的 GitHub 用户名，逗号分隔；省略则沿用原值。脚本不会回显 secret，
并会先备份一份 `.env`。

如果你把两个值发给 Claude，由 Claude 代跑同一条命令即可；也可以自己保存进仓库 secrets
（Settings → Secrets and variables → Actions）：

- `CONSOLE_GITHUB_CLIENT_ID`
- `CONSOLE_GITHUB_CLIENT_SECRET`

（后者只在 GHCR runner 部署路径里用到；当前这台的部署是工作站构建后 `up.sh`，直接改 env 文件更快。）

### 方式 B：只改 env 文件

```bash
ssh landui-001
sudo vi /opt/weaver-girl-console/deploy/.env
```

把这两行填上（其它行不动）：

```ini
CONSOLE_GITHUB_CLIENT_ID=Ov23li...
CONSOLE_GITHUB_CLIENT_SECRET=...
```

保存后执行 `/opt/weaver-girl-console/deploy/up.sh` 重建后端容器。不要在命令行里用
`export`/`echo` 传 secret，免得落进 shell 历史和进程表。

## 第 5 步：验证

```bash
curl -s https://weaver.myaigchub.cn/api/auth/github/status
# {"configured":true,"requireVerifiedEmail":true,"allowList":true}
```

然后浏览器打开 <https://weaver.myaigchub.cn/login>，应看到 **使用 GitHub 登录** 按钮：

1. 点按钮 → 跳到 `github.com/login/oauth/authorize`，确认应用名和你的账号，点 Authorize。
2. 回到 `https://weaver.myaigchub.cn/login#token=...`，前端取走 fragment 里的 JWT 并进入
   **总览**页；顶栏右侧出现 `@你的用户名` 与退出按钮。
3. 若不在允许名单，会回到登录页并显示「不在本控制台的允许名单内」；邮箱未验证则显示
   「GitHub 账号的邮箱未验证」（`CONSOLE_GITHUB_REQUIRE_VERIFIED_EMAIL=false` 可关闭邮箱要求，
   `CONSOLE_GITHUB_ALLOWED_LOGINS=` 留空则任何已验证邮箱的账号都能进）。

## 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 授权页报 `The redirect_uri MUST match the registered callback URL` | 第 2 步回调地址与控制台推导的不一致 | 回调必须是 `https://weaver.myaigchub.cn/api/auth/github/callback`；或设 `CONSOLE_GITHUB_REDIRECT_URI` 为你在 GitHub 上登记的那个 |
| 登录页显示「本部署没有配置 GitHub 登录」 | 后端没拿到 Client ID/Secret，或改完没重启 | `set-github-oauth.sh` 会等到 `configured:true`；手动改 env 的记得跑 `up.sh` |
| 授权后回到登录页提示 `oauth_state` | state 过期（10 分钟）或已用过 | 重新登录即可；Redis 不可达时 state 落在进程内，重启后端会让在途登录失效 |
| 授权后提示 `oauth_refused` | 不在允许名单或邮箱未验证 | 见第 5 步说明 |
| `Invalid client secret` | 生成的 secret 已 regenerate，或复制时带了空格 | 回应用页重新生成，重新执行第 4 步 |
| 想撤销某个应用的访问 | — | GitHub → Settings → Applications → Authorized OAuth Apps |

## 关于安全

- Client Secret 只放在 landui 的 `.env`（0600，root）和仓库 secrets 里，**不要**提交到仓库、
  贴进聊天记录或截图。
- 登录流程里，浏览器只拿到一次性 code 和最终的控制台 JWT；GitHub access token 不落库、
  不落日志（`GithubOAuthClient` 只在本次登录内用它读用户资料）。
- 控制台会话是 12 小时有效的 JWT（`CONSOLE_JWT_TTL` 可调），签名用 `CONSOLE_JWT_SECRET`；
  轮换它会让所有人重新登录。
