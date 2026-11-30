<%-- Included by every view. The including page must declare the page directive, the c taglib and ${title}. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> &middot; ReClaim</title>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/reclaim.css">
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="role" value="${sessionScope.currentUser.role}"/>
<%-- The servlet path of the original request (pages are forwarded to), used to highlight the current tab. --%>
<c:set var="here" value="${requestScope['javax.servlet.forward.servlet_path']}"/>
<nav class="navbar navbar-expand-lg navbar-dark navbar-reclaim mb-4">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${ctx}/app/board">ReClaim</a>
        <c:choose>
            <c:when test="${not empty sessionScope.currentUser}">
                <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mainNav"
                        aria-controls="mainNav" aria-expanded="false" aria-label="Menu"><span class="navbar-toggler-icon"></span></button>
                <div class="collapse navbar-collapse" id="mainNav">
                <ul class="navbar-nav me-auto flex-wrap">
                    <li class="nav-item"><a class="nav-link${here == '/app/board' ? ' active" aria-current="page' : ''}" href="${ctx}/app/board">Board</a></li>
                    <li class="nav-item"><a class="nav-link nav-ai${here == '/app/search' ? ' active" aria-current="page' : ''}" href="${ctx}/app/search">Smart Search <span class="badge ai-badge">AI</span></a></li>
                    <c:if test="${role != 'ADMIN'}">
                        <li class="nav-item"><a class="nav-link${here == '/app/reports/new' ? ' active" aria-current="page' : ''}" href="${ctx}/app/reports/new">Report an item</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/app/reports/mine' ? ' active" aria-current="page' : ''}" href="${ctx}/app/reports/mine">My reports</a></li>
                    </c:if>
                    <c:if test="${role == 'STUDENT'}">
                        <li class="nav-item"><a class="nav-link${here == '/app/claims/mine' ? ' active" aria-current="page' : ''}" href="${ctx}/app/claims/mine">My claims</a></li>
                    </c:if>
                    <c:if test="${role == 'STAFF'}">
                        <li class="nav-item"><a class="nav-link${here == '/staff/reports' ? ' active" aria-current="page' : ''}" href="${ctx}/staff/reports">Reports</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/staff/claims' ? ' active" aria-current="page' : ''}" href="${ctx}/staff/claims">Claims queue</a></li>
                    </c:if>
                    <c:if test="${role == 'ADMIN'}">
                        <li class="nav-item"><a class="nav-link${here == '/admin/accounts' ? ' active" aria-current="page' : ''}" href="${ctx}/admin/accounts">Accounts</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/admin/reports' ? ' active" aria-current="page' : ''}" href="${ctx}/admin/reports">Reports</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/admin/claims' ? ' active" aria-current="page' : ''}" href="${ctx}/admin/claims">Claims</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/admin/logs' ? ' active" aria-current="page' : ''}" href="${ctx}/admin/logs">Activity log</a></li>
                        <li class="nav-item"><a class="nav-link${here == '/admin/smartmatch' ? ' active" aria-current="page' : ''}" href="${ctx}/admin/smartmatch">Smart Match</a></li>
                    </c:if>
                </ul>
                <div class="d-flex flex-wrap align-items-center gap-2 py-2 py-lg-0">
                    <span class="navbar-text">Signed in as <strong><c:out value="${sessionScope.currentUser.name}"/></strong>
                        <span class="badge role-badge bg-secondary"><c:out value="${sessionScope.currentUser.roleLabel}"/></span></span>
                    <form method="post" action="${ctx}/logout" class="d-inline">
                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                        <button type="submit" class="btn btn-outline-light btn-sm">Log out</button>
                    </form>
                </div>
                </div>
            </c:when>
            <c:otherwise>
                <div class="ms-auto">
                    <a class="btn btn-outline-light btn-sm" href="${ctx}/login">Log in</a>
                    <a class="btn btn-light btn-sm" href="${ctx}/register">Register</a>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
<main class="container">
<c:if test="${not empty sessionScope.flash}">
    <%-- Already "show", so the message is readable even if the Bootstrap script fails to load. footer.jsp starts the auto-hide timer. No animation, so it doesn't blink in. --%>
    <div class="toast-container position-fixed top-0 end-0 mt-5 p-3">
        <div class="toast show text-bg-success border-0" role="status" aria-live="polite" aria-atomic="true" data-bs-delay="4000">
            <div class="d-flex">
                <div class="toast-body"><c:out value="${sessionScope.flash}"/></div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
            </div>
        </div>
    </div>
    <c:remove var="flash" scope="session"/>
</c:if>
<c:if test="${not empty sessionScope.flashError}">
    <div class="alert alert-danger" role="alert"><c:out value="${sessionScope.flashError}"/></div>
    <c:remove var="flashError" scope="session"/>
</c:if>
<c:if test="${not empty error}">
    <div class="alert alert-danger"><c:out value="${error}"/></div>
</c:if>
<c:if test="${not empty errors}">
    <div class="alert alert-danger">
        <ul class="mb-0">
            <c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach>
        </ul>
    </div>
</c:if>
